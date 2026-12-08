package com.flowable.gsd.work.mail;

import com.flowable.platform.engine.impl.eventregistry.mail.MailListenerContainerFactory;
import com.flowable.platform.engine.impl.eventregistry.mail.MailListenerEndpoint;
import jakarta.activation.DataHandler;
import jakarta.mail.MessagingException;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;
import org.flowable.common.engine.api.FlowableException;
import org.springframework.integration.core.MessageSource;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.dsl.Pollers;
import org.springframework.integration.support.MessageBuilder;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHandler;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;

/**
 * Email Inbound Channels that read FlowMail instead of an IMAP server: a channel whose URL is
 * {@code trainingmail://intake@flyable.com} polls the unread mail of that address and hands each one
 * to Flowable's handler as a {@link MimeMessage}, so it becomes a mail event and content items exactly
 * as IMAP mail does. Any other URL goes to Flowable's own factory unchanged.
 */
public class FlowMailListenerContainerFactory implements MailListenerContainerFactory {

    /** The same scheme as the other training environments, so their channel models work here too. */
    public static final String SCHEME = "trainingmail:";

    static final String ENTRY_HEADER = "flowMailEntryId";
    private static final Duration DEFAULT_POLLING_RATE = Duration.ofSeconds(10);

    private final FlowMailStore store;
    private final MailListenerContainerFactory flowables;

    public FlowMailListenerContainerFactory(FlowMailStore store, MailListenerContainerFactory flowables) {
        this.store = store;
        this.flowables = flowables;
    }

    @Override
    public IntegrationFlow createFlow(MailListenerEndpoint endpoint, MessageHandler handler) {
        String address = addressOf(endpoint.getUrl());
        if (address == null) {
            return flowables.createFlow(endpoint, handler);
        }
        Duration rate = endpoint.getPollingRate() == null ? DEFAULT_POLLING_RATE : endpoint.getPollingRate();
        boolean delete = Boolean.TRUE.equals(endpoint.getDeleteMessages());
        return IntegrationFlow.from(new InboxSource(store, address), spec -> spec.poller(Pollers.fixedDelay(rate).maxMessagesPerPoll(10)))
                .handle((Message<?> message) -> {
                    UUID entryId = message.getHeaders().get(ENTRY_HEADER, UUID.class);
                    try {
                        handler.handleMessage(message);
                    } finally {
                        // Read even when the handler failed: otherwise a mail that cannot become an
                        // event would be handed over again on every poll, for good.
                        if (delete) {
                            store.delete(entryId);
                        } else {
                            store.markRead(entryId);
                        }
                    }
                })
                .get();
    }

    /** The address of a {@code trainingmail:} URL ({@code trainingmail://a@b.ch} or {@code trainingmail:a@b.ch}), else null. */
    static String addressOf(String url) {
        if (url == null || !url.trim().toLowerCase(Locale.ROOT).startsWith(SCHEME)) {
            return null;
        }
        String rest = url.trim().substring(SCHEME.length()).replaceFirst("^/+", "");
        String address = rest.split("[/?#]", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!address.contains("@")) {
            throw new FlowableException("A FlowMail channel's URL names an address, like trainingmail://intake@flyable.com, not " + url);
        }
        return address;
    }

    /** The unread mail of the address, one at a time; asks the store again once all are handed over. */
    static class InboxSource implements MessageSource<MimeMessage> {

        private final FlowMailStore store;
        private final String address;
        private final Deque<FlowMailStore.Held> pending = new ArrayDeque<>();

        InboxSource(FlowMailStore store, String address) {
            this.store = store;
            this.address = address;
        }

        @Override
        public Message<MimeMessage> receive() {
            if (pending.isEmpty()) {
                pending.addAll(store.unreadInbox(address));
            }
            FlowMailStore.Held next = pending.poll();
            if (next == null) {
                return null;
            }
            try {
                return MessageBuilder.withPayload(toMimeMessage(store, next)).setHeader(ENTRY_HEADER, next.entry().id()).build();
            } catch (MessagingException e) {
                throw new FlowableException("Could not turn FlowMail " + next.entry().id() + " into a MIME message", e);
            }
        }
    }

    /** The mail as Flowable's mail channels read it from IMAP: text and HTML alternatives, then the attachments. */
    static MimeMessage toMimeMessage(FlowMailStore store, FlowMailStore.Held held) throws MessagingException {
        FlowMailStore.Mail mail = held.mail();
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        message.setFrom(new InternetAddress(mail.from()));
        if (!mail.to().isBlank()) {
            message.setRecipients(jakarta.mail.Message.RecipientType.TO, InternetAddress.parse(mail.to()));
        }
        if (!mail.cc().isBlank()) {
            message.setRecipients(jakarta.mail.Message.RecipientType.CC, InternetAddress.parse(mail.cc()));
        }
        message.setSubject(mail.subject() == null ? "" : mail.subject(), "UTF-8");
        message.setSentDate(Date.from(mail.sentAt()));

        MimeMultipart body = new MimeMultipart("alternative");
        MimeBodyPart text = new MimeBodyPart();
        text.setText(mail.text() == null ? "" : mail.text(), "UTF-8");
        body.addBodyPart(text);
        if (mail.html() != null && !mail.html().isBlank()) {
            MimeBodyPart html = new MimeBodyPart();
            html.setContent(mail.html(), "text/html; charset=UTF-8");
            body.addBodyPart(html);
        }

        MimeMultipart mixed = new MimeMultipart("mixed");
        MimeBodyPart content = new MimeBodyPart();
        content.setContent(body);
        mixed.addBodyPart(content);
        for (FlowMailStore.Attachment attachment : mail.attachments()) {
            byte[] data = store.attachmentData(held.entry().id(), attachment.id()).orElse(new byte[0]);
            MimeBodyPart part = new MimeBodyPart();
            part.setDataHandler(new DataHandler(new ByteArrayDataSource(data, attachment.contentType())));
            part.setFileName(attachment.filename());
            part.setDisposition(Part.ATTACHMENT);
            mixed.addBodyPart(part);
        }
        message.setContent(mixed);
        message.saveChanges();
        return message;
    }
}
