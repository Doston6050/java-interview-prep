package uz.javaprep.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AiSchemas {

    public static final Map<String, Object> EVALUATION = object(props(
            "score", type("integer"),
            "verdict", type("string"),
            "correct", array(type("string")),
            "missing", array(type("string")),
            "wrong", array(type("string")),
            "fullAnswer", type("string"),
            "code", type("string"),
            "followUp", type("string")));

    private static final Map<String, Object> ITEM = object(props(
            "id", type("string"),
            "kind", Map.of("type", "string", "enum", List.of("box", "circle", "arrow", "label")),
            "label", nullable("string"),
            "x", nullable("number"),
            "y", nullable("number"),
            "w", nullable("number"),
            "h", nullable("number"),
            "from", nullable("string"),
            "to", nullable("string"),
            "color", nullable("string")));

    private static final Map<String, Object> STEP = object(props(
            "caption", type("string"),
            "items", array(ITEM)));

    private static final Map<String, Object> BLOCK = object(props(
            "type", Map.of("type", "string", "enum", List.of("TEXT", "CODE", "ANIMATION", "ANALOGY", "MISTAKE", "INTERVIEW")),
            "title", nullable("string"),
            "text", nullable("string"),
            "language", nullable("string"),
            "code", nullable("string"),
            "caption", nullable("string"),
            "steps", Map.of("type", List.of("array", "null"), "items", STEP)));

    public static final Map<String, Object> LESSON = object(props("blocks", array(BLOCK)));

    private AiSchemas() {
    }

    private static Map<String, Object> type(String type) {
        return Map.of("type", type);
    }

    private static Map<String, Object> nullable(String type) {
        return Map.of("type", List.of(type, "null"));
    }

    private static Map<String, Object> array(Map<String, Object> items) {
        return Map.of("type", "array", "items", items);
    }

    private static Map<String, Object> props(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static Map<String, Object> object(Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", new ArrayList<>(properties.keySet()));
        schema.put("additionalProperties", false);
        return schema;
    }
}
