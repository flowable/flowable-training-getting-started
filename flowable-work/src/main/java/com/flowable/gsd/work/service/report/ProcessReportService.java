package com.flowable.gsd.work.service.report;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.flowable.common.engine.api.FlowableObjectNotFoundException;
import org.flowable.content.api.ContentItem;
import org.flowable.content.api.ContentService;
import org.flowable.engine.HistoryService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Generates a CSV report of a flight booking process (GSD6) from its historic data and stores it
 * as a content item of the process instance. Each row holds one field: Field,Value.
 */
@Service("processReportService")
public class ProcessReportService {

    private final HistoryService historyService;
    private final ContentService contentService;
    private final ObjectMapper objectMapper;

    public ProcessReportService(HistoryService historyService, ContentService contentService, ObjectMapper objectMapper) {
        this.historyService = historyService;
        this.contentService = contentService;
        this.objectMapper = objectMapper;
    }

    /**
     * @return the stored content item
     */
    public ContentItem generateProcessReport(String processInstanceId) {
        // The history also covers running instances, so the report works before and after the booking is completed
        HistoricProcessInstance processInstance = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .includeProcessVariables()
                .singleResult();
        if (processInstance == null) {
            throw new FlowableObjectNotFoundException("No process instance with id " + processInstanceId);
        }

        Map<String, Object> variables = processInstance.getProcessVariables();
        JsonNode departure = json(variables.get("departureInfos"));
        JsonNode returnFlight = json(variables.get("returnInfo"));
        JsonNode passenger = json(variables.get("passengerInformation"));

        StringWriter csv = new StringWriter();
        try (CSVPrinter printer = CSVFormat.EXCEL.builder().setHeader("Field", "Value").build().print(csv)) {
            printer.printRecord("Departure Airport", departure.path("airportCode").asString(""));
            printer.printRecord("Departure Time", departure.path("departureTime").asString(""));
            printer.printRecord("Return Airport", returnFlight.path("airportCode").asString(""));
            printer.printRecord("Return Time", returnFlight.path("departureTime").asString(""));
            printer.printRecord("Passenger First Name", passenger.path("firstName").asString(""));
            printer.printRecord("Passenger Last Name", passenger.path("lastName").asString(""));
            printer.printRecord("Passenger Email", passenger.path("emailAddress").asString(""));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write the report of process instance " + processInstanceId, e);
        }

        ContentItem contentItem = contentService.newContentItem();
        contentItem.setName("booking-report-" + processInstanceId + ".csv");
        contentItem.setMimeType("text/csv");
        contentItem.setProcessInstanceId(processInstanceId);
        contentItem.setScopeId(processInstanceId);
        contentItem.setScopeType("bpmn");
        contentItem.setTenantId(processInstance.getTenantId());
        contentService.saveContentItem(contentItem, new ByteArrayInputStream(csv.toString().getBytes(StandardCharsets.UTF_8)));
        return contentItem;
    }

    // JSON variables come back as JsonNode; a missing variable (e.g. no return flight) becomes an empty object
    private JsonNode json(Object value) {
        return value == null ? objectMapper.createObjectNode() : objectMapper.valueToTree(value);
    }
}
