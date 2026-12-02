package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.service.BoardingPassService;
import com.flowable.training.flowcrm.service.BoardingPassService.BoardingPassRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Base64;

@RestController
@RequestMapping("/api/boarding-pass")
@Tag(name = "Boarding Pass", description = "Operations for generating boarding passes")
public class BoardingPassController {

    private final BoardingPassService boardingPassService;

    public BoardingPassController(BoardingPassService boardingPassService) {
        this.boardingPassService = boardingPassService;
    }

    @Operation(operationId = "generateBoardingPassPdf", summary = "Generate boarding pass PDF",
            description = "Returns the PDF as base64 together with a file name and content type.")
    @PostMapping("/generate")
    public BoardingPassFile generate(@RequestBody BoardingPassRequest request) throws IOException {
        byte[] pdf = boardingPassService.generatePdf(request);
        return new BoardingPassFile("boarding-pass-" + request.ticketNumber() + ".pdf",
                Base64.getEncoder().encodeToString(pdf), MediaType.APPLICATION_PDF_VALUE);
    }

    public record BoardingPassFile(String fileName, String base64Content, String contentType) {
    }
}
