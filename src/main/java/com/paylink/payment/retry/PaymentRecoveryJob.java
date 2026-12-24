package com.paylink.payment.retry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.paylink.common.RetryCommand;
import com.paylink.common.RetryCommandRunner;
import com.paylink.payment.PaymentRepository;
import com.paylink.payment.PaymentService;
import com.paylink.payment.PaymentStatus;
import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

/** Finds payments that are waiting for something and creates one command for each. */
@Component
@ConditionalOnProperty(name = "paylink.workers.payments", havingValue = "true", matchIfMissing = true)
public class PaymentRecoveryJob {

    private static final Duration NEVER_SENT_AFTER = Duration.ofMinutes(1);

    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final RetryCommandRunner runner;
    private final SettingsService settings;
    private final Clock clock;

    public PaymentRecoveryJob(PaymentRepository paymentRepository, PaymentService paymentService,
                              RetryCommandRunner runner, SettingsService settings, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
        this.runner = runner;
        this.settings = settings;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 5_000)
    public void run() {
        Instant now = clock.instant();
        Instant noAnswerSince = now.minusSeconds(settings.getInt(SettingKey.BILLER_CALLBACK_WAIT_SECONDS));
        List<RetryCommand> commands = new ArrayList<>();

        paymentRepository.findIdsStuckIn(PaymentStatus.FUNDS_HELD.name(), now.minus(NEVER_SENT_AFTER))
                .forEach(id -> commands.add(new ResumeSubmissionCommand(paymentService, id)));
        paymentRepository.findIdsStuckIn(PaymentStatus.SENT_TO_BILLER.name(), noAnswerSince)
                .forEach(id -> commands.add(new GiveUpWaitingCommand(paymentService, id)));
        paymentRepository.findIdsDueForQuery(now)
                .forEach(id -> commands.add(new QueryUnknownPaymentCommand(paymentService, id)));

        runner.runAll(commands);
    }
}
