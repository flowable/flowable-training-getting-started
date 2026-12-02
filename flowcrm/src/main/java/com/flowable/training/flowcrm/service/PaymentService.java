package com.flowable.training.flowcrm.service;

import com.flowable.training.flowcrm.FlowCrmProperties;
import org.apache.commons.validator.routines.CreditCardValidator;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A simulated card processor: validates the card and "charges" it. */
@Service
public class PaymentService {

    private static final List<String> FRAUDULENT_CARDS = List.of("5105105105105100", "4012888888881881");

    private final FlowCrmProperties properties;

    public PaymentService(FlowCrmProperties properties) {
        this.properties = properties;
    }

    public boolean isValidCardNumber(String creditCardNumber) throws InterruptedException {
        simulateLatency();
        return creditCardNumber != null && new CreditCardValidator().isValid(stripWhitespace(creditCardNumber));
    }

    public PaymentResult charge(String creditCardNumber, String expiryDate, String cardholderName, String cvv, double amount)
            throws InterruptedException, PaymentException {
        String number = creditCardNumber == null ? null : stripWhitespace(creditCardNumber);
        if (!isValidCardNumber(number)) {
            throw new PaymentException("CARD_INVALID", "Invalid credit card number");
        }
        simulateLatency();
        if (expiryDate == null || !expiryDate.matches("[0-1][0-9]/[0-9][0-9]")) {
            throw new PaymentException("CARD_EXPIRY_DATE_INVALID", "Invalid expiry date format");
        }
        simulateLatency();
        if (isExpired(expiryDate)) {
            throw new PaymentException("CARD_EXPIRED", "Credit card is expired");
        }
        if (amount > properties.maxCreditCardAmount()) {
            throw new PaymentException("CARD_OVERDRAFT", "Amount is greater than the allowed threshold");
        }
        if (FRAUDULENT_CARDS.contains(number)) {
            throw new PaymentException("CARD_FRAUD", "Fraudulent credit card");
        }
        if (amount <= 0) {
            throw new PaymentException("CARD_FRAUD", "Amount must be greater than zero");
        }
        return new PaymentResult("TXN_" + UUID.randomUUID(), "success");
    }

    private boolean isExpired(String expiryDate) {
        int month = Integer.parseInt(expiryDate.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiryDate.substring(3, 5));
        if (month < 1 || month > 12) {
            return true;
        }
        return LocalDate.of(year, month, 1).isBefore(LocalDate.now().withDayOfMonth(1));
    }

    private void simulateLatency() throws InterruptedException {
        if (properties.creditCardValidationLatencyMs() > 0) {
            Thread.sleep(properties.creditCardValidationLatencyMs());
        }
    }

    private static String stripWhitespace(String s) {
        return s.replaceAll("\\s", "");
    }

    public record PaymentResult(String transactionId, String status) {
    }

    public static class PaymentException extends Exception {
        private final String errorCode;

        public PaymentException(String errorCode, String message) {
            super(message);
            this.errorCode = errorCode;
        }

        public String getErrorCode() {
            return errorCode;
        }
    }
}
