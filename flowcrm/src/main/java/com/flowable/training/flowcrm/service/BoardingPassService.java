package com.flowable.training.flowcrm.service;

import com.flowable.training.flowcrm.entity.Airport;
import com.flowable.training.flowcrm.repository.AirportRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** Renders a plain one-page boarding pass PDF. */
@Service
public class BoardingPassService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm z");

    private final AirportRepository airportRepository;

    public BoardingPassService(AirportRepository airportRepository) {
        this.airportRepository = airportRepository;
    }

    public byte[] generatePdf(BoardingPassRequest request) throws IOException {
        Map<String, String> lines = new LinkedHashMap<>();
        lines.put("Passenger", nz(request.firstName()) + " " + nz(request.lastName()));
        lines.put("Ticket", nz(request.ticketNumber()));
        lines.put("Flight", nz(request.flightNumber()));
        lines.put("From", airportName(request.departureAirportCode()));
        lines.put("To", airportName(request.arrivalAirportCode()));
        lines.put("Departure", format(request.departureTime()));
        lines.put("Arrival", format(request.arrivalTime()));
        lines.put("Seat", nz(request.seatNumber()));
        lines.put("Gate", nz(request.boardingGate()));
        lines.put("Comment", nz(request.airlineComment()));

        PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()));
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                float y = page.getMediaBox().getHeight() - 60;
                content.beginText();
                content.setFont(bold, 24);
                content.newLineAtOffset(50, y);
                content.showText("Flyable - Boarding Pass");
                content.endText();
                y -= 50;
                for (Map.Entry<String, String> line : lines.entrySet()) {
                    content.beginText();
                    content.setFont(bold, 12);
                    content.newLineAtOffset(50, y);
                    content.showText(line.getKey());
                    content.setFont(regular, 12);
                    content.newLineAtOffset(120, 0);
                    content.showText(line.getValue());
                    content.endText();
                    y -= 24;
                }
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    private String airportName(String code) {
        if (code == null) {
            return "";
        }
        return airportRepository.findByCodeIgnoreCase(code).map(Airport::getFullName).orElse(code);
    }

    private static String format(ZonedDateTime time) {
        return time == null ? "" : TIME.format(time);
    }

    /** Standard 14 fonts only cover WinAnsi; drop anything else so a stray character cannot break the PDF. */
    private static String nz(String s) {
        return s == null ? "" : s.replaceAll("[^\\x20-\\x7E\\xA0-\\xFF]", "?");
    }

    public record BoardingPassRequest(
            String ticketNumber,
            String firstName,
            String lastName,
            String flightNumber,
            String departureAirportCode,
            String arrivalAirportCode,
            ZonedDateTime departureTime,
            ZonedDateTime arrivalTime,
            String seatNumber,
            String boardingGate,
            String airlineComment,
            String caseInstanceId
    ) {
    }
}
