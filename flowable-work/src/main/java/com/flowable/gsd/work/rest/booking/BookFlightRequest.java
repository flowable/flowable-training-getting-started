package com.flowable.gsd.work.rest.booking;

/**
 * Request body of POST /airline-api/book-flight.
 *
 * @param flightNumber         the flight number, stored as the process variable "flightNumber" (shown by GSD8)
 * @param departureInfos       the outbound flight
 * @param returnInfo           the return flight, or null for a one-way booking
 * @param passengerInformation the passenger
 */
public record BookFlightRequest(String flightNumber, FlightInfo departureInfos, FlightInfo returnInfo, PassengerInformation passengerInformation) {

    public record FlightInfo(String airportCode, String bookedClass, String departureTime) {
    }

    public record PassengerInformation(String firstName, String lastName, String emailAddress) {
    }
}
