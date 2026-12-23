package uz.javaprep.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.ai.claude")
public record ClaudeProperties(
        String apiKey,
        String model,
        String baseUrl,
        String effortEval,
        String effortLesson,
        String effortTutor,
        int evalMaxTokens,
        int lessonMaxTokens,
        int tutorMaxTokens,
        boolean serverFallbacks,
        Duration timeout,
        int maxRetries) {

    public ClaudeProperties {
        model = blank(model) ? "claude-opus-5-6" : model.strip();
        baseUrl = blank(baseUrl) ? null : baseUrl.strip();
        effortEval = blank(effortEval) ? "medium" : effortEval.strip().toLowerCase();
        effortLesson = blank(effortLesson) ? "high" : effortLesson.strip().toLowerCase();
        effortTutor = blank(effortTutor) ? "low" : effortTutor.strip().toLowerCase();
        evalMaxTokens = evalMaxTokens <= 0 ? 4000 : evalMaxTokens;
        lessonMaxTokens = lessonMaxTokens <= 0 ? 32000 : lessonMaxTokens;
        tutorMaxTokens = tutorMaxTokens <= 0 ? 4000 : tutorMaxTokens;
        timeout = timeout == null ? Duration.ofMinutes(10) : timeout;
        maxRetries = maxRetries < 0 ? 1 : maxRetries;
    }

    public boolean hasKey() {
        return !blank(apiKey);
    }

    public String effortFor(AiTask task) {
        return switch (task) {
            case EVALUATION -> effortEval;
            case LESSON -> effortLesson;
            case TUTOR -> effortTutor;
        };
    }

    public int maxTokensFor(AiTask task) {
        return switch (task) {
            case EVALUATION -> evalMaxTokens;
            case LESSON -> lessonMaxTokens;
            case TUTOR -> tutorMaxTokens;
        };
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
