package com.paylink.common;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Runs commands one by one. One failing command never stops the others. */
@Component
public class RetryCommandRunner {

    private static final Logger log = LoggerFactory.getLogger(RetryCommandRunner.class);

    public void runAll(List<? extends RetryCommand> commands) {
        for (RetryCommand command : commands) {
            try {
                command.execute();
            } catch (RuntimeException ex) {
                log.warn("Command failed and will be retried: {}", command.describe(), ex);
            }
        }
    }
}
