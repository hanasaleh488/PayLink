package com.paylink.messaging;

import java.util.HashMap;
import java.util.Map;

import com.paylink.common.Json;

/** Something that happened. It carries all data its receivers need, so they do not have to ask back. */
public record DomainEvent(String eventId, String type, Map<String, String> data) {

    public String get(String name) {
        return data.get(name);
    }

    public Long getLong(String name) {
        return Long.valueOf(data.get(name));
    }

    public String toJson() {
        return Json.write(Map.of("eventId", eventId, "type", type, "data", data));
    }

    public static DomainEvent fromJson(String json) {
        Map<String, Object> message = Json.readMap(json);
        Map<String, String> data = new HashMap<>();
        ((Map<?, ?>) message.get("data")).forEach((key, value) -> data.put(key.toString(), value.toString()));
        return new DomainEvent((String) message.get("eventId"), (String) message.get("type"), data);
    }
}
