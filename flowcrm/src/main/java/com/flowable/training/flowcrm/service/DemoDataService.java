package com.flowable.training.flowcrm.service;

import com.flowable.training.flowcrm.FlowCrmProperties;
import com.flowable.training.flowcrm.entity.Airport;
import com.flowable.training.flowcrm.entity.Customer;
import com.flowable.training.flowcrm.entity.Ticket;
import com.flowable.training.flowcrm.repository.AirportRepository;
import com.flowable.training.flowcrm.repository.CustomerRepository;
import com.flowable.training.flowcrm.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Loads customers and airports from demo-data/ and generates tickets between them. */
@Service
public class DemoDataService implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(DemoDataService.class);

    private static final String[] AIRLINE_COMMENTS = {
            "Schedule change: Flight departs 30 minutes earlier.",
            "Seat reassigned to 12A due to operational needs.",
            "Passenger must check in at least 3 hours prior to departure.",
            "Meal preference: Vegetarian.",
            "Wheelchair assistance required at boarding and deplaning.",
            "Non-refundable ticket; changes incur a fee.",
            "Economy restricted fare (R class).",
            "2 checked bags allowed, max 23 kg each.",
            "Ensure valid Schengen visa before travel.",
            "Expect delays due to weather conditions at destination."
    };

    private final CustomerRepository customerRepository;
    private final AirportRepository airportRepository;
    private final TicketRepository ticketRepository;
    private final FlightInfoService flightInfoService;
    private final ObjectMapper objectMapper;
    private final FlowCrmProperties properties;

    public DemoDataService(CustomerRepository customerRepository, AirportRepository airportRepository,
                           TicketRepository ticketRepository, FlightInfoService flightInfoService,
                           ObjectMapper objectMapper, FlowCrmProperties properties) {
        this.customerRepository = customerRepository;
        this.airportRepository = airportRepository;
        this.ticketRepository = ticketRepository;
        this.flightInfoService = flightInfoService;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (properties.generateDemoData() && customerRepository.count() == 0) {
            resetData();
        }
    }

    @Transactional
    public void resetData() throws IOException {
        ticketRepository.deleteAll();
        customerRepository.deleteAll();
        airportRepository.deleteAll();

        List<Customer> customers = customerRepository.saveAll(read("demo-data/customers.json", new TypeReference<List<Customer>>() { }));
        List<Airport> airports = airportRepository.saveAll(read("demo-data/airports.json", new TypeReference<List<Airport>>() { }));
        ticketRepository.saveAll(generateTickets(customers, airports, 20));
        LOGGER.info("Demo data loaded: {} customers, {} airports, 20 tickets", customers.size(), airports.size());
    }

    private <T> T read(String path, TypeReference<T> type) throws IOException {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return objectMapper.readValue(in, type);
        }
    }

    private List<Ticket> generateTickets(List<Customer> customers, List<Airport> airports, int count) {
        Random random = new Random(1337);
        ZonedDateTime today = ZonedDateTime.now().truncatedTo(ChronoUnit.HOURS);
        List<Ticket> tickets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Customer customer = customers.get(random.nextInt(customers.size()));
            Airport from = airports.get(random.nextInt(airports.size()));
            Airport to = airports.get(random.nextInt(airports.size()));
            while (to == from) {
                to = airports.get(random.nextInt(airports.size()));
            }
            ZonedDateTime departure = today.plusDays(random.nextInt(1, 60)).withHour(random.nextInt(6, 22));

            Ticket ticket = new Ticket();
            ticket.setTicketNumber(String.format("%010d", random.nextLong(1_000_000_000L, 10_000_000_000L)));
            ticket.setCustomerId(customer.getId());
            ticket.setFirstName(customer.getFirstName());
            ticket.setLastName(customer.getLastName());
            ticket.setDepartureAirportCode(from.getCode());
            ticket.setArrivalAirportCode(to.getCode());
            ticket.setFlightNumber(flightInfoService.flightNumber(from.getCode(), to.getCode()));
            ticket.setDepartureTime(departure);
            ticket.setArrivalTime(flightInfoService.arrivalTime(departure, from.getCode(), to.getCode()));
            ticket.setSeatNumber(random.nextInt(1, 36) + String.valueOf((char) ('A' + random.nextInt(6))));
            ticket.setBoardingGate("Gate " + (char) ('A' + random.nextInt(26)) + random.nextInt(1, 10));
            ticket.setAirlineComment(random.nextBoolean() ? "" : AIRLINE_COMMENTS[random.nextInt(AIRLINE_COMMENTS.length)]);
            ticket.setCaseInstanceId(UUID.randomUUID().toString());
            tickets.add(ticket);
        }
        return tickets;
    }
}
