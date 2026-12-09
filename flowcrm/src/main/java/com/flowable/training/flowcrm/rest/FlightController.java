package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.service.FlightInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZonedDateTime;

@RestController
@RequestMapping("/api/flights")
@Tag(name = "Flights", description = "Flight numbers and arrival times for new flights")
public class FlightController {

    private final FlightInfoService flightInfoService;

    public FlightController(FlightInfoService flightInfoService) {
        this.flightInfoService = flightInfoService;
    }

    @Operation(operationId = "generateFlightNumber", summary = "A flight number for a new flight on a route, such as FL2921",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The flight number", content = @Content(mediaType = "application/json", schema = @Schema(implementation = FlightNumber.class)))
            })
    @GetMapping("/flight-number")
    public FlightNumber flightNumber(@RequestParam String departureAirport, @RequestParam String arrivalAirport) {
        return new FlightNumber(flightInfoService.flightNumber(departureAirport, arrivalAirport));
    }

    @Operation(operationId = "calculateArrivalTime", summary = "The arrival time of a flight leaving at departureTime (ISO 8601)",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The arrival time", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ArrivalTime.class)))
            })
    @GetMapping("/arrival-time")
    public ArrivalTime arrivalTime(@RequestParam String departureAirport, @RequestParam String arrivalAirport,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) ZonedDateTime departureTime) {
        return new ArrivalTime(flightInfoService.arrivalTime(departureTime, departureAirport, arrivalAirport));
    }

    public record FlightNumber(@Schema(example = "FL2921") String flightNumber) {
    }

    public record ArrivalTime(@Schema(example = "2026-12-09T14:35:00+01:00") ZonedDateTime arrivalTime) {
    }
}
