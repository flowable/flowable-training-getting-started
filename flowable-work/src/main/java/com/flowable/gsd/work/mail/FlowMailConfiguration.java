package com.flowable.gsd.work.mail;

import com.flowable.platform.engine.impl.eventregistry.mail.MailListenerContainerFactory;
import com.flowable.spring.boot.EngineConfigurationConfigurer;
import org.flowable.cmmn.spring.SpringCmmnEngineConfiguration;
import org.flowable.spring.SpringProcessEngineConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FlowMail in Work: the BPMN and CMMN engines send their mail to {@link FlowMailStore} instead of an
 * SMTP server, and Email Inbound Channels with a {@code trainingmail://} URL read it. Switch it off
 * with {@code flowmail.enabled=false} to mail through flowable.mail.server.* as usual.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "flowmail.enabled", havingValue = "true", matchIfMissing = true)
public class FlowMailConfiguration {

    @Bean
    public EngineConfigurationConfigurer<SpringProcessEngineConfiguration> flowMailProcessEngineConfigurer(
            FlowMailStore store, @Value("${flowable.mail.server.default-from:no-reply@flyable.com}") String defaultFrom) {
        return engineConfiguration -> engineConfiguration.setMailClientProvider(new FlowMailClientProvider(store, defaultFrom));
    }

    @Bean
    public EngineConfigurationConfigurer<SpringCmmnEngineConfiguration> flowMailCmmnEngineConfigurer(
            FlowMailStore store, @Value("${flowable.mail.server.default-from:no-reply@flyable.com}") String defaultFrom) {
        return engineConfiguration -> engineConfiguration.setMailClientProvider(new FlowMailClientProvider(store, defaultFrom));
    }

    /** Wraps Flowable's mail listener container factory, so trainingmail:// channels read FlowMail. Static: a BeanPostProcessor. */
    @Bean
    public static BeanPostProcessor flowMailListenerContainerFactoryPostProcessor(ObjectProvider<FlowMailStore> store) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof MailListenerContainerFactory flowables && !(bean instanceof FlowMailListenerContainerFactory)) {
                    return new FlowMailListenerContainerFactory(store.getObject(), flowables);
                }
                return bean;
            }
        };
    }
}
