package com.flowable.training.flowcrm.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Kept flat on purpose: airports are referenced by code and the customer by id,
 * exactly as they appear in the REST API.
 */
@Entity
@Table(name = "FLWC_TICKET")
public class Ticket {

    @Id
    @GeneratedValue
    private UUID id;
    private String ticketNumber;
    private String firstName;
    private String lastName;
    private String flightNumber;
    private String departureAirportCode;
    private String arrivalAirportCode;
    private ZonedDateTime departureTime;
    private ZonedDateTime arrivalTime;
    private String seatNumber;
    private String boardingGate;
    private String airlineComment = "";
    private String caseInstanceId;
    private UUID customerId;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTicketNumber() { return ticketNumber; }
    public void setTicketNumber(String ticketNumber) { this.ticketNumber = ticketNumber; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getFlightNumber() { return flightNumber; }
    public void setFlightNumber(String flightNumber) { this.flightNumber = flightNumber; }
    public String getDepartureAirportCode() { return departureAirportCode; }
    public void setDepartureAirportCode(String departureAirportCode) { this.departureAirportCode = departureAirportCode; }
    public String getArrivalAirportCode() { return arrivalAirportCode; }
    public void setArrivalAirportCode(String arrivalAirportCode) { this.arrivalAirportCode = arrivalAirportCode; }
    public ZonedDateTime getDepartureTime() { return departureTime; }
    public void setDepartureTime(ZonedDateTime departureTime) { this.departureTime = departureTime; }
    public ZonedDateTime getArrivalTime() { return arrivalTime; }
    public void setArrivalTime(ZonedDateTime arrivalTime) { this.arrivalTime = arrivalTime; }
    public String getSeatNumber() { return seatNumber; }
    public void setSeatNumber(String seatNumber) { this.seatNumber = seatNumber; }
    public String getBoardingGate() { return boardingGate; }
    public void setBoardingGate(String boardingGate) { this.boardingGate = boardingGate; }
    public String getAirlineComment() { return airlineComment; }
    public void setAirlineComment(String airlineComment) { this.airlineComment = airlineComment; }
    public String getCaseInstanceId() { return caseInstanceId; }
    public void setCaseInstanceId(String caseInstanceId) { this.caseInstanceId = caseInstanceId; }
    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
}
