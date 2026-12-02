package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.service.FlightInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZonedDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/flights")
@Tag(name = "Flights", description = "Flight numbers and arrival times for new flights")
public class FlightController {

    private final FlightInfoService flightInfoService;

    public FlightController(FlightInfoService flightInfoService) {
        this.flightInfoService = flightInfoService;
    }

    @Operation(operationId = "generateFlightNumber", summary = "A flight number for a new flight on a route, such as FL2921")
    @GetMapping("/flight-number")
    public Map<String, String> flightNumber(@RequestParam String departureAirport, @RequestParam String arrivalAirport) {
        return Map.of("flightNumber", flightInfoService.flightNumber(departureAirport, arrivalAirport));
    }

    @Operation(operationId = "calculateArrivalTime", summary = "The arrival time of a flight leaving at departureTime (ISO 8601)")
    @GetMapping("/arrival-time")
    public Map<String, ZonedDateTime> arrivalTime(@RequestParam String departureAirport, @RequestParam String arrivalAirport,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) ZonedDateTime departureTime) {
        return Map.of("arrivalTime", flightInfoService.arrivalTime(departureTime, departureAirport, arrivalAirport));
    }
}
