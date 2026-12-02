package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.service.PaymentService;
import com.flowable.training.flowcrm.service.PaymentService.PaymentException;
import com.flowable.training.flowcrm.service.PaymentService.PaymentResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@Tag(name = "Payment", description = "Operations for processing payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(operationId = "checkCreditCardNumber", summary = "Check a credit card number",
            description = "Returns isValid and the number checked. Never charges anything.")
    @PostMapping("/card-check")
    public Map<String, Object> checkCreditCardNumber(@RequestBody CardCheckRequest request) throws InterruptedException {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("isValid", paymentService.isValidCardNumber(request.creditCardNumber()));
        result.put("creditCardNumber", request.creditCardNumber());
        return result;
    }

    @Operation(operationId = "makePayment", summary = "Make a payment with a credit card",
            description = "Simulated charge. Fails with 400 and an errorCode of CARD_INVALID, CARD_EXPIRY_DATE_INVALID, "
                    + "CARD_EXPIRED, CARD_OVERDRAFT or CARD_FRAUD (cards 5105105105105100 and 4012888888881881).")
    @PostMapping("/charge")
    public ResponseEntity<?> charge(@RequestBody ChargeRequest request) throws InterruptedException {
        try {
            PaymentResult result = paymentService.charge(request.creditCardNumber(), request.expiryDate(),
                    request.cardholderName(), request.cvv(), request.amount());
            return ResponseEntity.ok(result);
        } catch (PaymentException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage(), e.getErrorCode(), "failed"));
        }
    }

    public record CardCheckRequest(
            @Schema(example = "4111 1111 1111 1111") String creditCardNumber
    ) {
    }

    public record ChargeRequest(
            @Schema(example = "4111 1111 1111 1111", description = "Credit card number") String creditCardNumber,
            @Schema(example = "12/29", description = "Expiry date in MM/YY format") String expiryDate,
            @Schema(example = "John Doe") String cardholderName,
            @Schema(example = "123") String cvv,
            @Schema(example = "100.0") double amount
    ) {
    }
}
