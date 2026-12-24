package com.paylink.common;

/**
 * Command pattern: one piece of work that can be attempted again later.
 * Schedulers only know this interface, not what is being retried.
 */
public interface RetryCommand {

    void execute();

    String describe();
}
