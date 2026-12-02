package com.flowable.training.flowcrm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FlowCrmApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlowCrmApplication.class, args);
    }
}
