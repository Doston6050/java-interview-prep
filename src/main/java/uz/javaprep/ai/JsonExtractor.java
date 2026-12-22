package uz.javaprep.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

public final class JsonExtractor {

    private JsonExtractor() {
    }

    public static JsonNode parseObject(ObjectMapper mapper, String raw) {
        if (raw == null) {
            throw new AiInvalidResponseException("empty response");
        }
        String text = raw.strip();
        if (text.startsWith("```")) {
            text = text.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```\\s*$", "");
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new AiInvalidResponseException("no JSON object in response");
        }
        try {
            JsonNode node = mapper.readTree(text.substring(start, end + 1));
            if (!node.isObject()) {
                throw new AiInvalidResponseException("response is not a JSON object");
            }
            return node;
        } catch (JsonProcessingException e) {
            throw new AiInvalidResponseException("invalid JSON: " + e.getOriginalMessage());
        }
    }

    public static String requireText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new AiInvalidResponseException("field '" + field + "' must be a non-empty string");
        }
        return value.asText().strip();
    }

    public static String optionalText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        if (!value.isTextual()) {
            throw new AiInvalidResponseException("field '" + field + "' must be a string");
        }
        return value.asText().strip();
    }

    public static List<String> stringList(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            throw new AiInvalidResponseException("field '" + field + "' is required");
        }
        if (!value.isArray()) {
            throw new AiInvalidResponseException("field '" + field + "' must be an array");
        }
        List<String> result = new ArrayList<>();
        for (JsonNode item : value) {
            if (!item.isTextual()) {
                throw new AiInvalidResponseException("field '" + field + "' must contain strings");
            }
            if (!item.asText().isBlank()) {
                result.add(item.asText().strip());
            }
        }
        return result;
    }
}
