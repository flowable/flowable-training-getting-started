package com.flowable.training.flowcrm.rest;

public record ErrorResponse(String message, String errorCode, String status) {

    public ErrorResponse(String message) {
        this(message, "", "");
    }
}
