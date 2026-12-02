package com.flowable.training.flowcrm.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Flight numbers and arrival times for new flights. */
@Service
public class FlightInfoService {

    private final List<FlightDuration> durations;

    public FlightInfoService(ObjectMapper objectMapper) {
        try (InputStream in = new ClassPathResource("demo-data/flight-durations.json").getInputStream()) {
            List<FlightDuration> tabled = objectMapper.readValue(in, new TypeReference<List<FlightDuration>>() { });
            List<FlightDuration> both = new ArrayList<>(tabled);
            tabled.forEach(d -> both.add(new FlightDuration(d.arrivalAirport(), d.departureAirport(), d.durationMinutes())));
            this.durations = List.copyOf(both);
        } catch (IOException e) {
            throw new UncheckedIOException("demo-data/flight-durations.json could not be read", e);
        }
    }

    /** "FL", two digits from the route, two random ones: FL2921. */
    public String flightNumber(String departureAirport, String arrivalAirport) {
        String route = String.format("%02d", Math.floorMod(departureAirport.hashCode() + arrivalAirport.hashCode(), 100));
        String random = String.format("%02d", ThreadLocalRandom.current().nextInt(100));
        return "FL" + route + random;
    }

    /** The tabled duration for the route; any other route gets a stable one between one and twelve hours. */
    public ZonedDateTime arrivalTime(ZonedDateTime departureTime, String departureAirport, String arrivalAirport) {
        for (FlightDuration duration : durations) {
            if (duration.departureAirport().equalsIgnoreCase(departureAirport)
                    && duration.arrivalAirport().equalsIgnoreCase(arrivalAirport)) {
                return departureTime.plusMinutes(duration.durationMinutes());
            }
        }
        int hash = Math.abs((departureAirport.toUpperCase() + arrivalAirport.toUpperCase()).hashCode() % 100_000);
        return departureTime.plusMinutes(60 + hash % (11 * 60));
    }

    record FlightDuration(String departureAirport, String arrivalAirport, int durationMinutes) {
    }
}
