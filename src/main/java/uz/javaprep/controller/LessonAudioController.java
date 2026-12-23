package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.AudioStatusDto;
import uz.javaprep.service.LessonAudioService;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@Tag(name = "Lessons")
@RestController
@RequiredArgsConstructor
public class LessonAudioController {

    private final LessonAudioService audioService;

    @Operation(summary = "Lesson audio holati")
    @GetMapping("/api/lessons/{id}/audio/status")
    public AudioStatusDto status(@PathVariable Long id, @RequestParam(required = false) String voice) {
        return audioService.status(id, voice);
    }

    @Operation(summary = "Lesson tushuntirishining mp3 audiosi (bir marta yaratiladi va keshlanadi)")
    @GetMapping(value = "/api/lessons/{id}/audio", produces = "audio/mpeg")
    public ResponseEntity<Resource> audio(@PathVariable Long id, @RequestParam(required = false) String voice) {
        Path path = audioService.audio(id, voice);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("audio/mpeg"))
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePrivate())
                .body(new FileSystemResource(path));
    }

    @Operation(summary = "Admin: lesson audiosini oldindan yaratish")
    @PostMapping("/api/admin/lessons/{id}/audio/generate")
    public AudioStatusDto generate(@PathVariable Long id, @RequestParam(required = false) String voice) {
        audioService.audio(id, voice);
        return audioService.status(id, voice);
    }
}
