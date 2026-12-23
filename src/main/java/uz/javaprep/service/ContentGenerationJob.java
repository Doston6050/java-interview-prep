package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import uz.javaprep.dto.GenerationJobDto;
import uz.javaprep.exception.ApiException;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContentGenerationJob {

    private final LessonContentService contentService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "content-generation");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile GenerationJobDto state = new GenerationJobDto(false, 0, 0, 0, null, null, null);

    public GenerationJobDto startMissing() {
        if (!running.compareAndSet(false, true)) {
            throw ApiException.conflict("Generatsiya allaqachon ishlayapti");
        }
        List<Long> ids = contentService.lessonsWithoutContent();
        Instant started = Instant.now();
        state = new GenerationJobDto(true, ids.size(), 0, 0, started, null, null);
        executor.submit(() -> run(ids, started));
        return state;
    }

    public GenerationJobDto state() {
        return state;
    }

    private void run(List<Long> ids, Instant started) {
        int done = 0;
        int failed = 0;
        String lastError = null;
        try {
            for (Long id : ids) {
                try {
                    contentService.generate(id);
                    done++;
                } catch (RuntimeException ex) {
                    failed++;
                    lastError = "lesson " + id + ": " + ex.getMessage();
                    log.warn("Content generation failed for lesson {}: {}", id, ex.getMessage());
                }
                state = new GenerationJobDto(true, ids.size(), done, failed, started, null, lastError);
            }
        } finally {
            state = new GenerationJobDto(false, ids.size(), done, failed, started, Instant.now(), lastError);
            running.set(false);
        }
    }
}
