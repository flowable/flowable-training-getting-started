package com.flowable.gsd.work;

import static org.assertj.core.api.Assertions.assertThat;

import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.test.Deployment;
import org.flowable.spring.impl.test.FlowableSpringExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Starts the whole Flowable Work application with the test configuration (src/test/resources/application.properties:
 * in-memory H2, no async executors, no Elasticsearch) and deploys the credit card process for each test.
 */
@SpringBootTest
@ExtendWith(SpringExtension.class)
@ExtendWith(FlowableSpringExtension.class)
public class CreditCardTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(CreditCardTest.class);

    @Autowired
    private RepositoryService repositoryService;

    @Test
    @Deployment(resources = "test-processes/credit-card.bpmn20.xml")
    void creditCardProcessIsDeployed() {
        ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey("creditCardProcess")
                .singleResult();

        assertThat(processDefinition).isNotNull();
        LOGGER.info("Process '{}' deployed successfully as {}", processDefinition.getKey(), processDefinition.getId());
    }

}
