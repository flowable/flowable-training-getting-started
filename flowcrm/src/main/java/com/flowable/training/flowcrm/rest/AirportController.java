package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.entity.Airport;
import com.flowable.training.flowcrm.entity.Ticket;
import com.flowable.training.flowcrm.repository.AirportRepository;
import com.flowable.training.flowcrm.repository.TicketRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/airports")
@Tag(name = "Airport", description = "Operations for managing airports")
public class AirportController {

    private final AirportRepository airports;
    private final TicketRepository tickets;
    private final ObjectMapper objectMapper;

    public AirportController(AirportRepository airports, TicketRepository tickets, ObjectMapper objectMapper) {
        this.airports = airports;
        this.tickets = tickets;
        this.objectMapper = objectMapper;
    }

    @Operation(operationId = "searchAirport", summary = "Search airports, optionally filtered by query criteria")
    @GetMapping
    public List<Airport> search(@RequestParam(required = false) String searchText,
                                @RequestParam(required = false) String name,
                                @RequestParam(required = false) String city,
                                @RequestParam(required = false) String country,
                                @RequestParam(required = false) String code,
                                @RequestParam(required = false) String type,
                                @RequestParam(defaultValue = "false") boolean onlyWithFlights) {
        Set<String> withFlights = new HashSet<>();
        if (onlyWithFlights) {
            for (Ticket t : tickets.findAll()) {
                withFlights.add(t.getDepartureAirportCode());
                withFlights.add(t.getArrivalAirportCode());
            }
        }
        return airports.findAll().stream()
                .filter(a -> Filters.contains(searchText, a.getName(), a.getCity(), a.getCountry(), a.getCode(), a.getType()))
                .filter(a -> Filters.eq(name, a.getName()))
                .filter(a -> Filters.eq(city, a.getCity()))
                .filter(a -> Filters.eq(country, a.getCountry()))
                .filter(a -> Filters.eq(code, a.getCode()))
                .filter(a -> Filters.eq(type, a.getType()))
                .filter(a -> !onlyWithFlights || withFlights.contains(a.getCode()))
                .toList();
    }

    @Operation(operationId = "findByIdAirport", summary = "Get an airport by id",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The airport", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Airport.class))),
                    @ApiResponse(responseCode = "404", description = "Airport not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable UUID id) {
        return airports.findById(id).<ResponseEntity<?>>map(ResponseEntity::ok).orElseGet(AirportController::notFound);
    }

    @Operation(operationId = "findByCodeAirport", summary = "Get an airport by its IATA code",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The airport", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Airport.class))),
                    @ApiResponse(responseCode = "404", description = "Airport not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/code/{code}")
    public ResponseEntity<?> getByCode(@PathVariable String code) {
        return airports.findByCodeIgnoreCase(code).<ResponseEntity<?>>map(ResponseEntity::ok).orElseGet(AirportController::notFound);
    }

    @Operation(operationId = "createAirport", summary = "Create an airport",
            responses = {
                    @ApiResponse(responseCode = "201", description = "The created airport", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Airport.class))),
                    @ApiResponse(responseCode = "409", description = "An airport with this code already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PostMapping
    public ResponseEntity<?> create(@RequestBody Airport airport) {
        if (airport.getCode() != null && airports.existsByCodeIgnoreCase(airport.getCode())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("Airport with the same code already exists"));
        }
        airport.setId(null);
        return ResponseEntity.status(HttpStatus.CREATED).body(airports.save(airport));
    }

    @Operation(operationId = "updateAirport", summary = "Update an airport; only the fields in the body are changed",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = Airport.class))),
            responses = {
                    @ApiResponse(responseCode = "200", description = "The updated airport", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Airport.class))),
                    @ApiResponse(responseCode = "404", description = "Airport not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody Map<String, Object> changes) {
        return airports.findById(id).<ResponseEntity<?>>map(airport -> {
            changes.remove("id");
            changes.remove("fullName");
            return ResponseEntity.ok(airports.save(objectMapper.updateValue(airport, changes)));
        }).orElseGet(AirportController::notFound);
    }

    @Operation(operationId = "deleteAirport", summary = "Delete an airport",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Airport deleted", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Airport not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable UUID id) {
        if (!airports.existsById(id)) {
            return notFound();
        }
        airports.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<?> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("Airport not found"));
    }
}
