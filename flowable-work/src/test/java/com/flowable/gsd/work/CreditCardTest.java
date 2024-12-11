package com.flowable.gsd.work;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.engine.test.Deployment;
import org.flowable.spring.impl.test.FlowableSpringExtension;
import org.flowable.task.api.Task;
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
 * <p>
 * The process: Enter Credit Card (user task) -> Validate Credit Card (service task) -> Card valid? (gateway)
 * -> Confirm Payment or Card Rejected (user tasks).
 */
@SpringBootTest
@ExtendWith(SpringExtension.class)
@ExtendWith(FlowableSpringExtension.class)
public class CreditCardTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(CreditCardTest.class);

    private static final String VALID_CARD = "4111111111111111";
    private static final String INVALID_CARD = "1234567890123456";

    @Autowired
    private RepositoryService repositoryService;

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private HistoryService historyService;

    @Test
    @Deployment(resources = "test-processes/credit-card.bpmn20.xml")
    void creditCardProcessIsDeployed() {
        ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey("creditCardProcess")
                .singleResult();

        assertThat(processDefinition).isNotNull();
        LOGGER.info("Process '{}' deployed successfully as {}", processDefinition.getKey(), processDefinition.getId());
    }

    @Test
    @Deployment(resources = "test-processes/credit-card.bpmn20.xml")
    void validCardLeadsToPaymentConfirmation() {
        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey("creditCardProcess");

        completeTask(processInstance, "enterCreditCard", Map.of("creditCard", VALID_CARD));

        assertThat(runtimeService.getVariable(processInstance.getId(), "cardValid")).isEqualTo(true);
        completeTask(processInstance, "confirmPayment", Map.of());

        assertProcessEndedAt(processInstance, "endPaid");
    }

    @Test
    @Deployment(resources = "test-processes/credit-card.bpmn20.xml")
    void invalidCardIsRejected() {
        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey("creditCardProcess");

        completeTask(processInstance, "enterCreditCard", Map.of("creditCard", INVALID_CARD));

        assertThat(runtimeService.getVariable(processInstance.getId(), "cardValid")).isEqualTo(false);
        completeTask(processInstance, "cardRejected", Map.of());

        assertProcessEndedAt(processInstance, "endRejected");
    }

    // Asserts that exactly one task is open, that it is the expected one, and completes it
    private void completeTask(ProcessInstance processInstance, String taskDefinitionKey, Map<String, Object> variables) {
        Task task = taskService.createTaskQuery().processInstanceId(processInstance.getId()).singleResult();
        assertThat(task).isNotNull();
        assertThat(task.getTaskDefinitionKey()).isEqualTo(taskDefinitionKey);
        taskService.complete(task.getId(), variables);
    }

    private void assertProcessEndedAt(ProcessInstance processInstance, String endEventId) {
        assertThat(runtimeService.createProcessInstanceQuery().processInstanceId(processInstance.getId()).count()).isZero();

        HistoricProcessInstance historicProcessInstance = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(processInstance.getId())
                .singleResult();
        assertThat(historicProcessInstance.getEndTime()).isNotNull();
        assertThat(historicProcessInstance.getEndActivityId()).isEqualTo(endEventId);

        assertThat(historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(processInstance.getId())
                .activityType("userTask")
                .list())
                .extracting(HistoricActivityInstance::getActivityId)
                .hasSize(2);
    }

}
