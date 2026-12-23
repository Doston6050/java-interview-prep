package uz.javaprep.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
        List<String> providerOrder,
        int dailyLimit,
        Duration defaultCooldown,
        Duration timeout,
        Provider gemini,
        Provider groq,
        Provider openrouter,
        Provider ollama,
        Duration overloadCooldown,
        Duration creditCooldown) {

    public AiProperties {
        if (providerOrder == null || providerOrder.isEmpty()) {
            providerOrder = List.of("claude", "gemini", "groq", "openrouter", "ollama");
        }
        providerOrder = providerOrder.stream().map(s -> s.strip().toLowerCase()).filter(s -> !s.isEmpty()).toList();
        if (!providerOrder.contains("claude")) {
            providerOrder = java.util.stream.Stream.concat(java.util.stream.Stream.of("claude"), providerOrder.stream()).toList();
        }
        if (dailyLimit <= 0) {
            dailyLimit = 50;
        }
        if (defaultCooldown == null) {
            defaultCooldown = Duration.ofSeconds(60);
        }
        if (timeout == null) {
            timeout = Duration.ofSeconds(60);
        }
        if (overloadCooldown == null) {
            overloadCooldown = Duration.ofSeconds(30);
        }
        if (creditCooldown == null) {
            creditCooldown = Duration.ofHours(1);
        }
        gemini = gemini == null ? new Provider(null, null, null) : gemini;
        groq = groq == null ? new Provider(null, null, null) : groq;
        openrouter = openrouter == null ? new Provider(null, null, null) : openrouter;
        ollama = ollama == null ? new Provider(null, null, null) : ollama;
    }

    public record Provider(String apiKey, String model, String baseUrl) {

        public boolean hasKey() {
            return apiKey != null && !apiKey.isBlank();
        }

        public boolean hasBaseUrl() {
            return baseUrl != null && !baseUrl.isBlank();
        }

        public String modelOr(String fallback) {
            return model == null || model.isBlank() ? fallback : model;
        }

        public String baseUrlOr(String fallback) {
            return hasBaseUrl() ? baseUrl.replaceAll("/+$", "") : fallback;
        }
    }
}
