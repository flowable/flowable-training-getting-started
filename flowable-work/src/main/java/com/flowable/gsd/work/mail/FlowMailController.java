package com.flowable.gsd.work.mail;

import org.flowable.idm.api.IdmIdentityService;
import org.flowable.idm.api.User;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The API of the Mail page in Work (static/ext/custom.js), for anyone signed in to Work. Mailboxes are
 * Work's users, by their email address, and every other address that has mail.
 */
@RestController
@RequestMapping("/flowmail-api")
@ConditionalOnProperty(name = "flowmail.enabled", havingValue = "true", matchIfMissing = true)
public class FlowMailController {

    private final FlowMailStore store;
    private final ObjectProvider<IdmIdentityService> identityService;

    public FlowMailController(FlowMailStore store, ObjectProvider<IdmIdentityService> identityService) {
        this.store = store;
        this.identityService = identityService;
    }

    public record Me(String userId, String displayName, String address) {
    }

    public record Mailbox(String address, String name, String userId, long unread) {
    }

    public record Mailboxes(List<Mailbox> users, List<Mailbox> others) {
    }

    public record Summary(UUID id, String from, String to, String subject, Instant sentAt, boolean read, int attachments) {
    }

    public record Detail(UUID id, String folder, String from, String to, String cc, String bcc, String subject,
                         Instant sentAt, String text, boolean html, List<FlowMailStore.Attachment> attachments) {
    }

    public record NewMail(String from, String to, String cc, String subject, String text) {
    }

    @GetMapping("/me")
    public Me me(Authentication authentication) {
        User user = user(authentication.getName());
        String name = user == null ? authentication.getName() : displayName(user);
        String address = user == null || blank(user.getEmail()) ? null : user.getEmail().trim().toLowerCase(Locale.ROOT);
        return new Me(authentication.getName(), name, address);
    }

    @GetMapping("/mailboxes")
    public Mailboxes mailboxes() {
        Map<String, Long> unread = new HashMap<>();
        store.addresses().forEach(count -> unread.put(count.address(), count.unread()));

        Map<String, Mailbox> users = new LinkedHashMap<>();
        Set<String> known = new HashSet<>();
        IdmIdentityService idm = identityService.getIfAvailable();
        List<User> workUsers = idm == null ? List.of() : idm.createUserQuery().orderByUserFirstName().asc().list();
        for (User user : workUsers) {
            if (blank(user.getEmail())) {
                continue;
            }
            String address = user.getEmail().trim().toLowerCase(Locale.ROOT);
            // Several users may share an address; the mailbox is the address, so it is listed once.
            users.putIfAbsent(address, new Mailbox(address, displayName(user), user.getId(), unread.getOrDefault(address, 0L)));
            known.add(address);
        }
        List<Mailbox> others = unread.entrySet().stream()
                .filter(entry -> !known.contains(entry.getKey()))
                .map(entry -> new Mailbox(entry.getKey(), null, null, entry.getValue()))
                .sorted((a, b) -> a.address().compareTo(b.address()))
                .toList();
        return new Mailboxes(new ArrayList<>(users.values()), others);
    }

    @GetMapping("/mailboxes/{address}/{folder}")
    public ResponseEntity<?> box(@PathVariable String address, @PathVariable String folder) {
        FlowMailStore.Folder which;
        try {
            which = FlowMailStore.Folder.valueOf(folder.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "No folder " + folder));
        }
        return ResponseEntity.ok(store.box(address, which).stream()
                .map(held -> new Summary(held.entry().id(), held.mail().from(), held.mail().to(), held.mail().subject(),
                        held.mail().sentAt(), held.entry().read(), held.mail().attachments().size()))
                .toList());
    }

    /** The whole mail; opening it marks it read. */
    @GetMapping("/entries/{id}")
    public ResponseEntity<?> entry(@PathVariable UUID id) {
        return store.entry(id).<ResponseEntity<?>>map(held -> {
            store.markRead(id);
            FlowMailStore.Mail mail = held.mail();
            boolean sent = held.entry().folder() == FlowMailStore.Folder.SENT;
            return ResponseEntity.ok(new Detail(id, held.entry().folder().name(), mail.from(), mail.to(), mail.cc(),
                    sent ? mail.bcc() : null, mail.subject(), mail.sentAt(), mail.text(),
                    mail.html() != null && !mail.html().isBlank(), mail.attachments()));
        }).orElseGet(FlowMailController::notFound);
    }

    /**
     * The mail's HTML, for a sandboxed frame: models put their own content into mails, so it runs no
     * script and loads nothing but inline styles and images.
     */
    @GetMapping("/entries/{id}/html")
    public ResponseEntity<?> html(@PathVariable UUID id) {
        return store.entry(id)
                .filter(held -> held.mail().html() != null)
                .<ResponseEntity<?>>map(held -> ResponseEntity.ok()
                        .header("Content-Security-Policy",
                                "sandbox; default-src 'none'; img-src data: http: https:; style-src 'unsafe-inline'; frame-ancestors 'self'")
                        .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                        .body(held.mail().html()))
                .orElseGet(FlowMailController::notFound);
    }

    @GetMapping("/entries/{id}/attachments/{attachmentId}")
    public ResponseEntity<?> attachment(@PathVariable UUID id, @PathVariable UUID attachmentId) {
        return store.entry(id)
                .flatMap(held -> held.mail().attachments().stream().filter(a -> a.id().equals(attachmentId)).findFirst())
                .flatMap(attachment -> store.attachmentData(id, attachmentId).map(data -> download(attachment, data)))
                .<ResponseEntity<?>>map(found -> found)
                .orElseGet(FlowMailController::notFound);
    }

    @DeleteMapping("/entries/{id}")
    public ResponseEntity<?> delete(@PathVariable UUID id) {
        return store.delete(id) ? ResponseEntity.noContent().build() : notFound();
    }

    /** Written on the Mail page: sent as any address, so trainees can play the customer too. */
    @PostMapping("/messages")
    public ResponseEntity<?> send(@RequestBody NewMail mail) {
        try {
            FlowMailStore.Mail sent = store.deliver(new FlowMailStore.Outgoing(mail.from(), listOf(mail.to()), listOf(mail.cc()),
                    List.of(), mail.subject(), mail.text(), null, List.of()));
            return ResponseEntity.ok(Map.of("id", sent.id()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private User user(String userId) {
        IdmIdentityService idm = identityService.getIfAvailable();
        return idm == null ? null : idm.createUserQuery().userId(userId).singleResult();
    }

    private static String displayName(User user) {
        if (!blank(user.getDisplayName())) {
            return user.getDisplayName();
        }
        String name = ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                + (user.getLastName() == null ? "" : user.getLastName())).trim();
        return name.isEmpty() ? user.getId() : name;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static List<String> listOf(String value) {
        return blank(value) ? List.of() : List.of(value);
    }

    private static ResponseEntity<byte[]> download(FlowMailStore.Attachment attachment, byte[] data) {
        MediaType type;
        try {
            type = MediaType.parseMediaType(attachment.contentType());
        } catch (RuntimeException e) {
            type = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(attachment.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(data);
    }

    private static ResponseEntity<?> notFound() {
        return ResponseEntity.status(404).body(Map.of("error", "No such mail"));
    }
}
