package uz.javaprep.tts;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app.tts")
public record TtsProperties(String storageDir, String defaultVoice, List<String> voices, Duration timeout, Yandex yandex) {

    public TtsProperties {
        if (storageDir == null || storageDir.isBlank()) {
            storageDir = "storage";
        }
        if (voices == null || voices.isEmpty()) {
            voices = List.of("zamira", "yulduz");
        }
        if (defaultVoice == null || defaultVoice.isBlank() || !voices.contains(defaultVoice)) {
            defaultVoice = voices.get(0);
        }
        if (timeout == null) {
            timeout = Duration.ofSeconds(60);
        }
        if (yandex == null) {
            yandex = new Yandex(null, null, null, null);
        }
    }

    public record Yandex(String apiKey, String folderId, String baseUrl, String lang) {

        public boolean hasKey() {
            return apiKey != null && !apiKey.isBlank();
        }

        public String url() {
            return baseUrl == null || baseUrl.isBlank() ? "https://tts.api.cloud.yandex.net/speech/v1/tts:synthesize" : baseUrl;
        }

        public String language() {
            return lang == null || lang.isBlank() ? "uz-UZ" : lang;
        }
    }
}
