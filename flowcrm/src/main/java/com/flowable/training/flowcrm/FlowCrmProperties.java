package com.flowable.training.flowcrm;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "flowcrm")
public record FlowCrmProperties(
        boolean generateDemoData,
        long customerValidationLatencyMs,
        long creditCardValidationLatencyMs,
        double maxCreditCardAmount
) {
}
