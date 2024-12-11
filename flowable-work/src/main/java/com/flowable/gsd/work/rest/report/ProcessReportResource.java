package com.flowable.gsd.work.rest.report;

import org.flowable.content.api.ContentItem;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.flowable.gsd.work.service.report.ProcessReportService;

@RestController
@RequestMapping("/airline-api")
public class ProcessReportResource {

    private final ProcessReportService processReportService;

    public ProcessReportResource(ProcessReportService processReportService) {
        this.processReportService = processReportService;
    }

    @PostMapping("/bookings/{processInstanceId}/report")
    public ReportResponse generateReport(@PathVariable String processInstanceId) {
        ContentItem contentItem = processReportService.generateProcessReport(processInstanceId);
        return new ReportResponse(contentItem.getId(), contentItem.getName());
    }

    public record ReportResponse(String contentItemId, String name) {
    }
}
