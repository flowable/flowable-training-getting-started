package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.service.DemoDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin", description = "Maintenance operations")
public class AdminController {

    private final DemoDataService demoDataService;

    public AdminController(DemoDataService demoDataService) {
        this.demoDataService = demoDataService;
    }

    @Operation(operationId = "resetData", summary = "Delete all data and load the demo data again")
    @PostMapping("/reset-data")
    public void resetData() throws IOException {
        demoDataService.resetData();
    }
}
