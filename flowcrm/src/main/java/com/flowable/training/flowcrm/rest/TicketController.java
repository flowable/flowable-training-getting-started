package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.entity.Ticket;
import com.flowable.training.flowcrm.repository.AirportRepository;
import com.flowable.training.flowcrm.repository.CustomerRepository;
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

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/tickets")
@Tag(name = "Ticket", description = "Operations for managing tickets")
public class TicketController {

    private final TicketRepository tickets;
    private final CustomerRepository customers;
    private final AirportRepository airports;
    private final ObjectMapper objectMapper;

    public TicketController(TicketRepository tickets, CustomerRepository customers, AirportRepository airports,
                            ObjectMapper objectMapper) {
        this.tickets = tickets;
        this.customers = customers;
        this.airports = airports;
        this.objectMapper = objectMapper;
    }

    @Operation(operationId = "searchTicket", summary = "Search tickets, optionally filtered by query criteria")
    @GetMapping
    public List<Ticket> search(@RequestParam(required = false) String searchText,
                               @RequestParam(required = false) String ticketNumber,
                               @RequestParam(required = false) String firstName,
                               @RequestParam(required = false) String lastName,
                               @RequestParam(required = false) String flightNumber,
                               @RequestParam(required = false) String departureAirportCode,
                               @RequestParam(required = false) String arrivalAirportCode,
                               @RequestParam(required = false) ZonedDateTime departureTime,
                               @RequestParam(required = false) ZonedDateTime arrivalTime,
                               @RequestParam(required = false) String seatNumber,
                               @RequestParam(required = false) String boardingGate,
                               @RequestParam(required = false) String airlineComment,
                               @RequestParam(required = false) String caseInstanceId,
                               @RequestParam(required = false) UUID customerId) {
        return tickets.findAll().stream()
                .filter(t -> Filters.contains(searchText, t.getTicketNumber(), t.getFirstName(), t.getLastName(),
                        t.getFlightNumber(), t.getDepartureAirportCode(), t.getArrivalAirportCode(), t.getSeatNumber(),
                        t.getBoardingGate(), t.getAirlineComment(), t.getCaseInstanceId()))
                .filter(t -> Filters.eq(ticketNumber, t.getTicketNumber()))
                .filter(t -> Filters.eq(firstName, t.getFirstName()))
                .filter(t -> Filters.eq(lastName, t.getLastName()))
                .filter(t -> Filters.eq(flightNumber, t.getFlightNumber()))
                .filter(t -> Filters.eq(departureAirportCode, t.getDepartureAirportCode()))
                .filter(t -> Filters.eq(arrivalAirportCode, t.getArrivalAirportCode()))
                .filter(t -> departureTime == null || (t.getDepartureTime() != null && departureTime.isEqual(t.getDepartureTime())))
                .filter(t -> arrivalTime == null || (t.getArrivalTime() != null && arrivalTime.isEqual(t.getArrivalTime())))
                .filter(t -> Filters.eq(seatNumber, t.getSeatNumber()))
                .filter(t -> Filters.eq(boardingGate, t.getBoardingGate()))
                .filter(t -> Filters.eq(airlineComment, t.getAirlineComment()))
                .filter(t -> Filters.eq(caseInstanceId, t.getCaseInstanceId()))
                .filter(t -> Filters.eq(customerId, t.getCustomerId()))
                .toList();
    }

    @Operation(operationId = "findByIdTicket", summary = "Get a ticket by id",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The ticket", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Ticket.class))),
                    @ApiResponse(responseCode = "404", description = "Ticket not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable UUID id) {
        return tickets.findById(id).<ResponseEntity<?>>map(ResponseEntity::ok).orElseGet(TicketController::notFound);
    }

    @Operation(operationId = "createTicket", summary = "Create a ticket",
            responses = {
                    @ApiResponse(responseCode = "201", description = "The created ticket", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Ticket.class))),
                    @ApiResponse(responseCode = "404", description = "Customer or airport not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PostMapping
    public ResponseEntity<?> create(@RequestBody Ticket ticket) {
        ResponseEntity<?> invalid = validateReferences(ticket);
        if (invalid != null) {
            return invalid;
        }
        ticket.setId(null);
        return ResponseEntity.status(HttpStatus.CREATED).body(tickets.save(ticket));
    }

    @Operation(operationId = "updateTicket", summary = "Update a ticket; only the fields in the body are changed",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = Ticket.class))),
            responses = {
                    @ApiResponse(responseCode = "200", description = "The updated ticket", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Ticket.class))),
                    @ApiResponse(responseCode = "404", description = "Ticket, customer or airport not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody Map<String, Object> changes) {
        return tickets.findById(id).<ResponseEntity<?>>map(ticket -> {
            changes.remove("id");
            Ticket updated = objectMapper.updateValue(ticket, changes);
            ResponseEntity<?> invalid = validateReferences(updated);
            if (invalid != null) {
                throw new InvalidReference(invalid);
            }
            return ResponseEntity.ok(tickets.save(updated));
        }).orElseGet(TicketController::notFound);
    }

    @Operation(operationId = "deleteTicket", summary = "Delete a ticket",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Ticket deleted", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Ticket not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable UUID id) {
        if (!tickets.existsById(id)) {
            return notFound();
        }
        tickets.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    /** Rolls back the update transaction and answers with the 404 it carries. */
    @ExceptionHandler(InvalidReference.class)
    public ResponseEntity<?> onInvalidReference(InvalidReference e) {
        return e.response;
    }

    private ResponseEntity<?> validateReferences(Ticket ticket) {
        if (ticket.getCustomerId() == null || !customers.existsById(ticket.getCustomerId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("Customer not found"));
        }
        if (ticket.getDepartureAirportCode() == null || !airports.existsByCodeIgnoreCase(ticket.getDepartureAirportCode())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("Departure airport not found"));
        }
        if (ticket.getArrivalAirportCode() == null || !airports.existsByCodeIgnoreCase(ticket.getArrivalAirportCode())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("Arrival airport not found"));
        }
        return null;
    }

    private static ResponseEntity<?> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("Ticket not found"));
    }

    static class InvalidReference extends RuntimeException {
        final transient ResponseEntity<?> response;

        InvalidReference(ResponseEntity<?> response) {
            this.response = response;
        }
    }
}
