package com.paylink.integration;

/** The request was sent but there was no usable answer: timeout, broken connection or server error. */
public class BillerCallException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BillerCallException(String message, Throwable cause) {
        super(message, cause);
    }

    public BillerCallException(String message) {
        super(message);
    }
}
