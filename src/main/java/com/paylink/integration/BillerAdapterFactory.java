package com.paylink.integration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/** Factory pattern: gives the adapter that belongs to a biller code. */
@Component
public class BillerAdapterFactory {

    private final Map<String, BillerAdapter> adapters = new HashMap<>();

    /** Spring passes every BillerAdapter bean, so a new biller needs no change here. */
    public BillerAdapterFactory(List<BillerAdapter> adapters) {
        for (BillerAdapter adapter : adapters) {
            if (this.adapters.put(adapter.billerCode(), adapter) != null) {
                throw new IllegalStateException("Two adapters use the code " + adapter.billerCode());
            }
        }
    }

    public BillerAdapter getAdapter(String billerCode) {
        BillerAdapter adapter = adapters.get(billerCode);
        if (adapter == null) {
            throw new IllegalArgumentException("No adapter for biller " + billerCode);
        }
        return adapter;
    }

    public boolean hasAdapter(String billerCode) {
        return adapters.containsKey(billerCode);
    }
}
