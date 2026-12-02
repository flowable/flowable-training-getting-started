package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.FlowCrmProperties;
import com.flowable.training.flowcrm.entity.Customer;
import com.flowable.training.flowcrm.repository.CustomerRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.validator.routines.EmailValidator;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "Customer", description = "Operations for managing customers")
public class CustomerController {

    private final CustomerRepository customers;
    private final ObjectMapper objectMapper;
    private final FlowCrmProperties properties;

    public CustomerController(CustomerRepository customers, ObjectMapper objectMapper, FlowCrmProperties properties) {
        this.customers = customers;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Operation(operationId = "searchCustomer", summary = "Search customers, optionally filtered by query criteria")
    @GetMapping
    public List<Customer> search(@RequestParam(required = false) String searchText,
                                 @RequestParam(required = false) String firstName,
                                 @RequestParam(required = false) String lastName,
                                 @RequestParam(required = false) String email,
                                 @RequestParam(required = false) String phone,
                                 @RequestParam(required = false) LocalDate dateOfBirth,
                                 @RequestParam(required = false) Boolean isBlacklisted,
                                 @RequestParam(required = false) Integer trustScore) {
        return customers.findAll().stream()
                .filter(c -> Filters.contains(searchText, c.getFirstName(), c.getLastName(), c.getEmail(), c.getPhone()))
                .filter(c -> Filters.eq(firstName, c.getFirstName()))
                .filter(c -> Filters.eq(lastName, c.getLastName()))
                .filter(c -> Filters.eq(email, c.getEmail()))
                .filter(c -> Filters.eq(phone, c.getPhone()))
                .filter(c -> Filters.eq(dateOfBirth, c.getDateOfBirth()))
                .filter(c -> Filters.eq(isBlacklisted, c.isBlacklisted()))
                .filter(c -> Filters.eq(trustScore, c.getTrustScore()))
                .toList();
    }

    @Operation(operationId = "findByIdCustomer", summary = "Get a customer by id")
    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable UUID id) {
        return customers.findById(id).<ResponseEntity<?>>map(ResponseEntity::ok).orElseGet(CustomerController::notFound);
    }

    @Operation(operationId = "findByEmailCustomer", summary = "Get a customer by email")
    @GetMapping("/email/{email}")
    public ResponseEntity<?> getByEmail(@PathVariable String email) {
        if (!EmailValidator.getInstance().isValid(email)) {
            return ResponseEntity.badRequest().body(new ErrorResponse("Invalid email format"));
        }
        return customers.findByEmailIgnoreCase(email).<ResponseEntity<?>>map(ResponseEntity::ok).orElseGet(CustomerController::notFound);
    }

    @Operation(operationId = "createCustomer", summary = "Create a customer")
    @PostMapping
    public ResponseEntity<?> create(@RequestBody Customer customer) {
        if (customer.getEmail() != null && customers.existsByEmailIgnoreCase(customer.getEmail())) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Customer with this email already exists"));
        }
        customer.setId(null);
        customer.setAvatar("https://eu.ui-avatars.com/api/?name="
                + URLEncoder.encode(customer.getFirstName() + " " + customer.getLastName(), StandardCharsets.UTF_8));
        return ResponseEntity.status(HttpStatus.CREATED).body(customers.save(customer));
    }

    @Operation(operationId = "updateCustomer", summary = "Update a customer; only the fields in the body are changed",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = Customer.class))))
    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody Map<String, Object> changes) {
        return customers.findById(id).<ResponseEntity<?>>map(customer -> {
            changes.remove("id");
            return ResponseEntity.ok(customers.save(objectMapper.updateValue(customer, changes)));
        }).orElseGet(CustomerController::notFound);
    }

    @Operation(operationId = "patchCustomer", summary = "Partially update a customer",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = Customer.class))))
    @PatchMapping("/{id}")
    @Transactional
    public ResponseEntity<?> patch(@PathVariable UUID id, @RequestBody Map<String, Object> changes) {
        return update(id, changes);
    }

    @Operation(operationId = "updateCustomerFromBody", summary = "Update a customer whose id is in the request body",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = Customer.class))))
    @PutMapping
    @Transactional
    public ResponseEntity<?> updateFromBody(@RequestBody Map<String, Object> changes) {
        if (changes.get("id") == null) {
            return ResponseEntity.badRequest().body(new ErrorResponse("Customer id is required in the request body"));
        }
        return update(UUID.fromString(changes.get("id").toString()), changes);
    }

    @Operation(operationId = "patchCustomerFromBody", summary = "Partially update a customer whose id is in the request body",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = Customer.class))))
    @PatchMapping
    @Transactional
    public ResponseEntity<?> patchFromBody(@RequestBody Map<String, Object> changes) {
        return updateFromBody(changes);
    }

    @Operation(operationId = "deleteCustomer", summary = "Delete a customer")
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable UUID id) {
        if (!customers.existsById(id)) {
            return notFound();
        }
        customers.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(operationId = "checkCustomerIsBlacklistedByEmail",
            summary = "Check whether a customer is blacklisted (deliberately slow, see flowcrm.customer-validation-latency-ms)")
    @GetMapping("/is-blacklisted")
    public ResponseEntity<Map<String, Object>> isBlacklisted(@RequestParam String email) throws InterruptedException {
        Thread.sleep(properties.customerValidationLatencyMs());
        return customers.findByEmailIgnoreCase(email)
                .map(c -> ResponseEntity.ok(Map.<String, Object>of("isBlacklisted", c.isBlacklisted())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Customer not found")));
    }

    private static ResponseEntity<?> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("Customer not found"));
    }
}
