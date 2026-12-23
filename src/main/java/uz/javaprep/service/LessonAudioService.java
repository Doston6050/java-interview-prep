package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import uz.javaprep.dto.AudioStatusDto;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.entity.LessonAudio;
import uz.javaprep.entity.LessonContent;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.LessonAudioRepository;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.tts.Pronouncer;
import uz.javaprep.tts.TtsException;
import uz.javaprep.tts.TtsProperties;
import uz.javaprep.tts.TtsProvider;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class LessonAudioService {

    private final TtsProvider ttsProvider;
    private final TtsProperties properties;
    private final LessonAudioRepository audioRepository;
    private final LessonRepository lessonRepository;
    private final LessonContentService contentService;
    private final TransactionTemplate transactionTemplate;
    private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();

    public AudioStatusDto status(Long lessonId, String requestedVoice) {
        String voice = voice(requestedVoice);
        LessonContent content = contentService.find(lessonId).orElse(null);
        boolean ready = content != null && current(lessonId, voice, audioHash(content)).isPresent();
        return new AudioStatusDto(lessonId, voice, ready, content != null && ttsProvider.isConfigured(), properties.voices());
    }

    public Path audio(Long lessonId, String requestedVoice) {
        String voice = voice(requestedVoice);
        LessonContent content = contentService.find(lessonId)
                .orElseThrow(() -> ApiException.notFound("Bu lesson uchun tushuntirish hali tayyorlanmagan"));
        Optional<Path> cached = current(lessonId, voice, audioHash(content));
        if (cached.isPresent()) {
            return cached.get();
        }
        Object lock = locks.computeIfAbsent(lessonId + ":" + voice, k -> new Object());
        synchronized (lock) {
            LessonContent fresh = contentService.find(lessonId).orElseThrow();
            Optional<Path> again = current(lessonId, voice, audioHash(fresh));
            if (again.isPresent()) {
                return again.get();
            }
            return generate(lessonId, voice, fresh);
        }
    }

    private Path generate(Long lessonId, String voice, LessonContent content) {
        if (!ttsProvider.isConfigured()) {
            throw ApiException.unavailable("Ovoz xizmati sozlanmagan");
        }
        List<ContentBlock> blocks = contentService.blocks(content);
        String text = Pronouncer.uzbekText(LessonContentService.speechText(blocks));
        byte[] mp3;
        try {
            mp3 = ttsProvider.synthesize(text, voice);
        } catch (TtsException ex) {
            log.warn("TTS failed for lesson {}: {}", lessonId, ex.getMessage());
            throw ApiException.unavailable("Ovoz yaratib bo'lmadi, keyinroq urinib ko'ring");
        }
        String fileName = "lesson-" + lessonId + "-" + voice + "-" + audioHash(content).substring(0, 12) + ".mp3";
        Path dir = audioDir();
        Path target = dir.resolve(fileName);
        try {
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "audio-", ".tmp");
            Files.write(tmp, mp3);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String oldFile = transactionTemplate.execute(status -> {
            LessonAudio audio = audioRepository.findByLessonIdAndVoice(lessonId, voice).orElse(null);
            String previous = null;
            if (audio == null) {
                audio = new LessonAudio();
                audio.setLesson(lessonRepository.getReferenceById(lessonId));
                audio.setVoice(voice);
            } else {
                previous = audio.getFileName();
            }
            audio.setContentHash(audioHash(content));
            audio.setFileName(fileName);
            audio.setSizeBytes((long) mp3.length);
            audio.setProvider(ttsProvider.name());
            audioRepository.save(audio);
            return previous;
        });
        if (oldFile != null && !oldFile.equals(fileName)) {
            try {
                Files.deleteIfExists(dir.resolve(oldFile));
            } catch (IOException e) {
                log.warn("Could not delete old audio {}", oldFile);
            }
        }
        log.info("Audio generated for lesson {} ({} bytes)", lessonId, mp3.length);
        return target;
    }

    private Optional<Path> current(Long lessonId, String voice, String hash) {
        return audioRepository.findByLessonIdAndVoice(lessonId, voice)
                .filter(a -> a.getContentHash().equals(hash))
                .map(a -> audioDir().resolve(a.getFileName()))
                .filter(Files::isRegularFile);
    }

    static String audioHash(LessonContent content) {
        return LessonContentService.hash(content.getContentHash() + "|" + Pronouncer.VERSION);
    }

    private Path audioDir() {
        return Path.of(properties.storageDir(), "audio");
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
