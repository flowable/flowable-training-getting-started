package com.flowable.gsd.work.airport;

import java.util.List;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Service
public class AirportService {

    private final List<Airport> airports = List.of(
            new Airport("Zurich Airport", "CH", "Zurich", "ZRH"),
            new Airport("Geneva Airport", "CH", "Geneva", "GVA"),
            new Airport("Madrid-Barajas Airport", "ES", "Madrid", "MAD")
    );

    /**
     * Returns the airports Flyable serves, filtered by country if one is given.
     *
     * @param country a raw country code such as " ch ", or null/blank for all airports
     */
    public List<Airport> getAirports(String country) {
        String countryCode = StringUtils.trimToEmpty(country).toUpperCase(Locale.ROOT);
        if (countryCode.isEmpty()) {
            return airports;
        }
        return airports.stream()
                .filter(airport -> airport.country().equals(countryCode))
                .toList();
    }

}
