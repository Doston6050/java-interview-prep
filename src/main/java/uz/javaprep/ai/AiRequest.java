package uz.javaprep.ai;

import java.util.List;
import java.util.Map;

public record AiRequest(List<AiMessage> messages, boolean jsonOutput, double temperature, int maxTokens, AiTask task,
                        Map<String, Object> schema) {

    public AiRequest(List<AiMessage> messages, boolean jsonOutput, double temperature, int maxTokens) {
        this(messages, jsonOutput, temperature, maxTokens, jsonOutput ? AiTask.EVALUATION : AiTask.TUTOR, null);
    }

    public static AiRequest json(List<AiMessage> messages, int maxTokens) {
        return new AiRequest(messages, true, 0.2, maxTokens);
    }

    public static AiRequest json(List<AiMessage> messages, int maxTokens, AiTask task, Map<String, Object> schema) {
        return new AiRequest(messages, true, 0.2, maxTokens, task, schema);
    }

    public static AiRequest text(List<AiMessage> messages, int maxTokens) {
        return new AiRequest(messages, false, 0.5, maxTokens);
    }

    public String systemText() {
        return messages.stream().filter(m -> m.role() == AiRole.SYSTEM).map(AiMessage::content)
                .reduce((a, b) -> a + "\n\n" + b).orElse("");
    }

    public List<AiMessage> conversation() {
        return messages.stream().filter(m -> m.role() != AiRole.SYSTEM).toList();
    }
}
