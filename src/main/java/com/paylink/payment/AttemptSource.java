package com.paylink.payment;

/** How PayLink learned the biller's answer. */
public enum AttemptSource {
    SUBMIT, QUERY, CALLBACK, SETTLEMENT, WATCHDOG
}
