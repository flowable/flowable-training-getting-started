package com.flowable.training.flowcrm.rest;

import com.flowable.training.flowcrm.service.PaymentService;
import com.flowable.training.flowcrm.service.PaymentService.PaymentException;
import com.flowable.training.flowcrm.service.PaymentService.PaymentResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/payment")
@Tag(name = "Payment", description = "Operations for processing payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(operationId = "checkCreditCardNumber", summary = "Check a credit card number",
            description = "Returns isValid and the number checked. Never charges anything.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The result of the check", content = @Content(mediaType = "application/json", schema = @Schema(implementation = CardCheckResult.class)))
            })
    @PostMapping("/card-check")
    public CardCheckResult checkCreditCardNumber(@RequestBody CardCheckRequest request) throws InterruptedException {
        return new CardCheckResult(paymentService.isValidCardNumber(request.creditCardNumber()), request.creditCardNumber());
    }

    @Operation(operationId = "makePayment", summary = "Make a payment with a credit card",
            description = "Simulated charge. Fails with 400 and an errorCode of CARD_INVALID, CARD_EXPIRY_DATE_INVALID, "
                    + "CARD_EXPIRED, CARD_OVERDRAFT or CARD_FRAUD (cards 5105105105105100 and 4012888888881881).",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The payment", content = @Content(mediaType = "application/json", schema = @Schema(implementation = PaymentResult.class))),
                    @ApiResponse(responseCode = "400", description = "The payment failed; see errorCode", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
            })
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

    public record CardCheckResult(
            @Schema(example = "true") boolean isValid,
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
