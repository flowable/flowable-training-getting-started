package com.flowable.gsd.work.rest.booking;

import org.flowable.common.engine.api.FlowableIllegalArgumentException;
import org.flowable.engine.runtime.ProcessInstance;
import org.springframework.http.ProblemDetail;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.flowable.gsd.work.service.booking.FlightBookingService;

@RestController
@RequestMapping("/airline-api")
public class BookFlightResource {

    private final FlightBookingService flightBookingService;

    public BookFlightResource(FlightBookingService flightBookingService) {
        this.flightBookingService = flightBookingService;
    }

    @PostMapping("/book-flight")
    public ResponseEntity<BookFlightResponse> bookFlight(@RequestBody BookFlightRequest request) {
        ProcessInstance processInstance = flightBookingService.bookFlight(request);
        return ResponseEntity.ok(new BookFlightResponse(processInstance.getId()));
    }

    // An incomplete request is the caller's fault: answer 400 instead of 500
    @ExceptionHandler(FlowableIllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(FlowableIllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
