package com.paylink.common;

import java.util.Map;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** The only class that touches the JSON library, so the rest of the code works with maps. */
public final class Json {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private Json() {
    }

    public static String write(Object value) {
        return MAPPER.writeValueAsString(value);
    }

    /** Throws a RuntimeException when the text is not a JSON object. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> readMap(String text) {
        Map<String, Object> map = MAPPER.readValue(text, Map.class);
        if (map == null) {
            throw new IllegalArgumentException("Empty JSON document");
        }
        return map;
    }
}
