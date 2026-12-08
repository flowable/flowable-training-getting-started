package com.flowable.gsd.work.mail;

import jakarta.activation.DataSource;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.mail.common.api.MailMessage;
import org.flowable.mail.common.api.MailResponse;
import org.flowable.mail.common.api.client.FlowableMailClient;
import org.flowable.mail.common.api.client.MailClientProvider;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The BPMN and CMMN engines' mail client: every mail task, and every mail a model sends, goes to
 * {@link FlowMailStore} instead of an SMTP server. Set on the engines by {@link FlowMailConfiguration}.
 */
public class FlowMailClientProvider implements MailClientProvider {

    private final FlowMailStore store;
    private final String defaultFrom;

    public FlowMailClientProvider(FlowMailStore store, String defaultFrom) {
        this.store = store;
        this.defaultFrom = defaultFrom;
    }

    @Override
    public FlowableMailClient getMailClient(String tenantId) {
        return request -> {
            FlowMailStore.Outgoing outgoing = toOutgoing(request.message());
            return () -> {
                try {
                    String id = store.deliver(outgoing).id().toString();
                    return (MailResponse) () -> id;
                } catch (IllegalArgumentException e) {
                    throw new FlowableException("FlowMail did not deliver the mail: " + e.getMessage(), e);
                }
            };
        };
    }

    FlowMailStore.Outgoing toOutgoing(MailMessage message) {
        String from = message.getFrom() == null || message.getFrom().isBlank() ? defaultFrom : message.getFrom();
        return new FlowMailStore.Outgoing(from, list(message.getTo()), list(message.getCc()), list(message.getBcc()),
                message.getSubject(), message.getPlainContent(), message.getHtmlContent(), attachments(message.getAttachments()));
    }

    private static List<String> list(Collection<String> values) {
        return values == null ? List.of() : new ArrayList<>(values);
    }

    private static List<FlowMailStore.NewAttachment> attachments(Collection<DataSource> sources) {
        List<FlowMailStore.NewAttachment> attachments = new ArrayList<>();
        if (sources == null) {
            return attachments;
        }
        for (DataSource source : sources) {
            try (InputStream data = source.getInputStream()) {
                attachments.add(new FlowMailStore.NewAttachment(source.getName(), source.getContentType(), data.readAllBytes()));
            } catch (IOException e) {
                throw new FlowableException("Could not read the attachment " + source.getName(), e);
            }
        }
        return attachments;
    }
}
