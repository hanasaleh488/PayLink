package com.paylink.reconciliation;

import org.springframework.stereotype.Component;

import com.paylink.messaging.DomainEvent;
import com.paylink.messaging.DomainEventObserver;
import com.paylink.messaging.EventType;

@Component
public class ReconciliationObserver implements DomainEventObserver {

    private final ReconciliationService reconciliationService;

    public ReconciliationObserver(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @Override
    public boolean isInterestedIn(String eventType) {
        return EventType.SETTLEMENT_RECEIVED.equals(eventType);
    }

    @Override
    public void onEvent(DomainEvent event) {
        reconciliationService.reconcile(event.getLong("settlementFileId"));
    }
}
