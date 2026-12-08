package com.flowable.gsd.work.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * FlowMail: a dummy mail server inside Work. Every mail the processes and cases send lands here
 * instead of on an SMTP server, in its sender's Sent folder and each recipient's Inbox. An address
 * is a mailbox as soon as mail reaches it. Nothing ever leaves Work.
 *
 * <p>In memory only, attachments included: a restart of Work empties every mailbox.
 */
@Component
public class FlowMailStore {

    /** Loose on purpose: training addresses are made up, and any address is a mailbox here. */
    static final Pattern ADDRESS = Pattern.compile("[^\\s@<>,;\"]+@[^\\s@<>,;\"]+");

    public enum Folder {
        INBOX, SENT
    }

    public record Attachment(UUID id, String filename, String contentType, long size) {
    }

    /** A mail in one mailbox: the sender's Sent folder or a recipient's Inbox. Addresses are lower case. */
    public record Entry(UUID id, String address, Folder folder, boolean read) {
    }

    public record Mail(UUID id, String from, String to, String cc, String bcc, String subject,
                       String text, String html, Instant sentAt, List<Attachment> attachments, List<Entry> entries) {

        Mail withEntries(List<Entry> newEntries) {
            return new Mail(id, from, to, cc, bcc, subject, text, html, sentAt, attachments, newEntries);
        }
    }

    /** A mail as one mailbox holds it. */
    public record Held(Entry entry, Mail mail) {
    }

    public record AddressCount(String address, long unread) {
    }

    /** A mail to deliver. Addresses may carry a display name, {@code Anna <anna@x.ch>}. */
    public record Outgoing(String from, List<String> to, List<String> cc, List<String> bcc, String subject,
                           String text, String html, List<NewAttachment> attachments) {
    }

    public record NewAttachment(String filename, String contentType, byte[] data) {
    }

    private final Map<UUID, Mail> mails = new LinkedHashMap<>();
    private final Map<UUID, UUID> mailOfEntry = new HashMap<>();
    private final Map<UUID, byte[]> attachmentData = new HashMap<>();
    private final long limit;

    public FlowMailStore(@Value("${flowmail.limit:50MB}") DataSize limit) {
        this.limit = limit.toBytes();
    }

    /**
     * Stores the mail and puts it into its sender's Sent folder and each recipient's Inbox.
     *
     * @throws IllegalArgumentException for a bad sender or recipient, or when the mail would go over the limit
     */
    public synchronized Mail deliver(Outgoing mail) {
        String from = address(mail.from());
        if (from == null) {
            throw new IllegalArgumentException("Not a sender address: " + mail.from());
        }
        List<String> to = addresses(mail.to());
        List<String> cc = addresses(mail.cc());
        List<String> bcc = addresses(mail.bcc());
        if (to.isEmpty() && cc.isEmpty() && bcc.isEmpty()) {
            throw new IllegalArgumentException("A mail needs at least one recipient");
        }
        List<NewAttachment> files = mail.attachments() == null ? List.of() : mail.attachments();
        long size = files.stream().mapToLong(a -> a.data().length).sum() + bytes(mail.subject()) + bytes(mail.text()) + bytes(mail.html());
        if (used() + size > limit) {
            throw new IllegalArgumentException("FlowMail would take up more than " + limit / (1024 * 1024)
                    + " MB, so this mail was not delivered. Delete some mail first.");
        }

        List<Attachment> attachments = new ArrayList<>();
        for (NewAttachment file : files) {
            Attachment attachment = new Attachment(UUID.randomUUID(), blankToDefault(file.filename(), "attachment"),
                    blankToDefault(file.contentType(), "application/octet-stream"), file.data().length);
            attachments.add(attachment);
            attachmentData.put(attachment.id(), file.data());
        }
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry(UUID.randomUUID(), from, Folder.SENT, true));
        Set<String> recipients = new LinkedHashSet<>(to);
        recipients.addAll(cc);
        recipients.addAll(bcc);
        for (String recipient : recipients) {
            entries.add(new Entry(UUID.randomUUID(), recipient, Folder.INBOX, false));
        }
        Mail stored = new Mail(UUID.randomUUID(), from, String.join(", ", to), String.join(", ", cc), String.join(", ", bcc),
                mail.subject(), mail.text(), mail.html(), Instant.now(), List.copyOf(attachments), List.copyOf(entries));
        put(stored);
        return stored;
    }

    /** A folder of one mailbox, newest first. */
    public synchronized List<Held> box(String address, Folder folder) {
        String wanted = address(address);
        return mails.values().stream()
                .flatMap(mail -> mail.entries().stream()
                        .filter(entry -> entry.folder() == folder && entry.address().equals(wanted))
                        .map(entry -> new Held(entry, mail)))
                .sorted(Comparator.comparing((Held held) -> held.mail().sentAt()).reversed())
                .toList();
    }

    /** The unread mail of an inbox, oldest first: what an inbound channel reads. */
    public synchronized List<Held> unreadInbox(String address) {
        return box(address, Folder.INBOX).stream()
                .filter(held -> !held.entry().read())
                .sorted(Comparator.comparing((Held held) -> held.mail().sentAt()))
                .toList();
    }

    /** Every address that has mail, with its unread count. */
    public synchronized List<AddressCount> addresses() {
        Map<String, Long> counts = new TreeMap<>();
        for (Mail mail : mails.values()) {
            for (Entry entry : mail.entries()) {
                counts.merge(entry.address(), entry.folder() == Folder.INBOX && !entry.read() ? 1L : 0L, Long::sum);
            }
        }
        return counts.entrySet().stream().map(e -> new AddressCount(e.getKey(), e.getValue())).toList();
    }

    public synchronized Optional<Held> entry(UUID entryId) {
        UUID mailId = mailOfEntry.get(entryId);
        Mail mail = mailId == null ? null : mails.get(mailId);
        if (mail == null) {
            return Optional.empty();
        }
        return mail.entries().stream().filter(e -> e.id().equals(entryId)).findFirst().map(e -> new Held(e, mail));
    }

    public synchronized boolean markRead(UUID entryId) {
        Optional<Held> held = entry(entryId);
        held.ifPresent(found -> {
            if (!found.entry().read()) {
                put(found.mail().withEntries(found.mail().entries().stream()
                        .map(e -> e.id().equals(entryId) ? new Entry(e.id(), e.address(), e.folder(), true) : e)
                        .toList()));
            }
        });
        return held.isPresent();
    }

    /** Takes the mail out of this mailbox; the mail itself goes once no mailbox holds it. */
    public synchronized boolean delete(UUID entryId) {
        Optional<Held> held = entry(entryId);
        if (held.isEmpty()) {
            return false;
        }
        Mail mail = held.get().mail();
        mailOfEntry.remove(entryId);
        List<Entry> remaining = mail.entries().stream().filter(e -> !e.id().equals(entryId)).toList();
        if (remaining.isEmpty()) {
            mails.remove(mail.id());
            mail.attachments().forEach(a -> attachmentData.remove(a.id()));
        } else {
            put(mail.withEntries(remaining));
        }
        return true;
    }

    /** An attachment's bytes, if the entry holds it. */
    public synchronized Optional<byte[]> attachmentData(UUID entryId, UUID attachmentId) {
        return entry(entryId)
                .filter(held -> held.mail().attachments().stream().anyMatch(a -> a.id().equals(attachmentId)))
                .map(held -> attachmentData.getOrDefault(attachmentId, new byte[0]));
    }

    /** The bare address, lower case, of {@code anna@x.ch} or {@code Anna Meier <anna@x.ch>}; null if none. */
    static String address(String value) {
        if (value == null) {
            return null;
        }
        String candidate = value.trim();
        int open = candidate.lastIndexOf('<');
        int close = candidate.lastIndexOf('>');
        if (open >= 0 && close > open) {
            candidate = candidate.substring(open + 1, close).trim();
        }
        return ADDRESS.matcher(candidate).matches() ? candidate.toLowerCase(Locale.ROOT) : null;
    }

    /** Every address in the values, comma- or semicolon-separated ones split. */
    static List<String> addresses(Collection<String> values) {
        if (values == null) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        values.stream()
                .flatMap(value -> value == null ? Stream.empty() : Stream.of(value.split("[,;]")))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .forEach(value -> {
                    String normalized = address(value);
                    if (normalized == null) {
                        throw new IllegalArgumentException("Not an address: " + value);
                    }
                    result.add(normalized);
                });
        return List.copyOf(result);
    }

    private long used() {
        return mails.values().stream()
                .mapToLong(mail -> mail.attachments().stream().mapToLong(Attachment::size).sum()
                        + bytes(mail.subject()) + bytes(mail.text()) + bytes(mail.html()))
                .sum();
    }

    private static long bytes(String value) {
        return value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
    }

    private static String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private void put(Mail mail) {
        mails.put(mail.id(), mail);
        mail.entries().forEach(entry -> mailOfEntry.put(entry.id(), mail.id()));
    }
}
