package com.flowable.gsd.work.service.booking;

import org.flowable.common.engine.api.FlowableIllegalArgumentException;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.engine.runtime.ProcessInstanceBuilder;
import org.springframework.stereotype.Service;

import com.flowable.gsd.work.rest.booking.BookFlightRequest;

import tools.jackson.databind.ObjectMapper;

/**
 * Starts the flight booking process (example-apps/GSD6.zip) with the data of a booking request.
 */
@Service
public class FlightBookingService {

    public static final String FLIGHT_BOOKING_PROCESS_KEY = "flightBookingProcess";

    private final RuntimeService runtimeService;
    private final ObjectMapper objectMapper;

    public FlightBookingService(RuntimeService runtimeService, ObjectMapper objectMapper) {
        this.runtimeService = runtimeService;
        this.objectMapper = objectMapper;
    }

    public ProcessInstance bookFlight(BookFlightRequest request) {
        if (request.departureInfos() == null || request.passengerInformation() == null) {
            throw new FlowableIllegalArgumentException("departureInfos and passengerInformation are required");
        }

        // Store the objects as JSON variables: unlike POJOs they can be used in forms and are shown in Control/Inspect
        ProcessInstanceBuilder builder = runtimeService.createProcessInstanceBuilder()
                .processDefinitionKey(FLIGHT_BOOKING_PROCESS_KEY)
                .name("Flight booking for " + request.passengerInformation().firstName() + " " + request.passengerInformation().lastName())
                .variable("departureInfos", objectMapper.valueToTree(request.departureInfos()))
                .variable("passengerInformation", objectMapper.valueToTree(request.passengerInformation()));

        if (request.flightNumber() != null) {
            builder.variable("flightNumber", request.flightNumber());
        }
        if (request.returnInfo() != null) {
            builder.variable("returnInfo", objectMapper.valueToTree(request.returnInfo()));
        }

        return builder.start();
    }
}
