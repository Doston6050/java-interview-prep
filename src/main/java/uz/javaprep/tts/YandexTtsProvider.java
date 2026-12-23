package uz.javaprep.tts;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.io.ByteArrayOutputStream;
import java.util.List;

public class YandexTtsProvider implements TtsProvider {

    static final int MAX_CHUNK = 4500;

    private final RestClient restClient;
    private final TtsProperties.Yandex settings;

    public YandexTtsProvider(RestClient restClient, TtsProperties.Yandex settings) {
        this.restClient = restClient;
        this.settings = settings;
    }

    @Override
    public String name() {
        return "yandex";
    }

    @Override
    public boolean isConfigured() {
        return settings.hasKey();
    }

    @Override
    public byte[] synthesize(String text, String voice) {
        List<String> parts = SpeechTextPreparer.chunks(text, MAX_CHUNK);
        if (parts.isEmpty()) {
            throw new TtsException("Ovozga aylantirish uchun matn yo'q");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (String part : parts) {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("text", part);
            form.add("lang", settings.language());
            form.add("voice", voice);
            form.add("format", "mp3");
            if (settings.folderId() != null && !settings.folderId().isBlank()) {
                form.add("folderId", settings.folderId());
            }
            try {
                byte[] bytes = restClient.post()
                        .uri(settings.url())
                        .header("Authorization", "Api-Key " + settings.apiKey())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form)
                        .retrieve()
                        .body(byte[].class);
                if (bytes == null || bytes.length == 0) {
                    throw new TtsException("Yandex SpeechKit bo'sh javob qaytardi");
                }
                out.writeBytes(bytes);
            } catch (RestClientResponseException ex) {
                throw new TtsException("Yandex SpeechKit xatosi: HTTP " + ex.getStatusCode().value(), ex);
            } catch (RestClientException ex) {
                throw new TtsException("Yandex SpeechKit bilan bog'lanib bo'lmadi", ex);
            }
        }
        return out.toByteArray();
    }
}
