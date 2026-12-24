package com.paylink.integration;

/** The connection could not be opened, so the biller certainly did not receive the request. */
public class BillerUnreachableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BillerUnreachableException(String message, Throwable cause) {
        super(message, cause);
    }
}
