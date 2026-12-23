package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import uz.javaprep.dto.SpeechStatusDto;
import uz.javaprep.exception.ApiException;
import uz.javaprep.tts.SpeechTextPreparer;
import uz.javaprep.tts.TtsException;
import uz.javaprep.tts.TtsProperties;
import uz.javaprep.tts.TtsProvider;

import java.time.Duration;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class SpeechService {

    static final int HOURLY_LIMIT = 40;

    private final TtsProvider ttsProvider;
    private final TtsProperties properties;
    private final RequestRateLimiter rateLimiter;

    public SpeechStatusDto status() {
        return new SpeechStatusDto(ttsProvider.isConfigured(), properties.defaultVoice(), properties.voices());
    }

    public byte[] synthesize(Long userId, String text, String requestedVoice) {
        if (!ttsProvider.isConfigured()) {
            throw ApiException.unavailable("Ovoz xizmati sozlanmagan");
        }
        String voice = voice(requestedVoice);
        String cleaned = SpeechTextPreparer.clean(text);
        if (cleaned.isBlank()) {
            throw ApiException.badRequest("O'qish uchun matn yo'q");
        }
        if (!rateLimiter.tryAcquire("tts:" + userId, HOURLY_LIMIT, Duration.ofHours(1))) {
            throw ApiException.tooManyRequests("Ovozli o'qish limiti tugadi, birozdan keyin urinib ko'ring");
        }
        try {
            return ttsProvider.synthesize(cleaned, voice);
        } catch (TtsException ex) {
            log.warn("TTS failed for user {}: {}", userId, ex.getMessage());
            throw ApiException.unavailable("Ovoz yaratib bo'lmadi, keyinroq urinib ko'ring");
        }
    }

    private String voice(String requested) {
        if (requested == null || requested.isBlank()) {
            return properties.defaultVoice();
        }
        String v = requested.strip().toLowerCase(Locale.ROOT);
        if (!properties.voices().contains(v)) {
            throw ApiException.badRequest("Noma'lum ovoz: " + requested);
        }
        return v;
    }
}
