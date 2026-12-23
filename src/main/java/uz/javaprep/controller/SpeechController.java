package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.SpeechRequest;
import uz.javaprep.dto.SpeechSegmentsRequest;
import uz.javaprep.dto.SpeechStatusDto;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.SpeechService;
import uz.javaprep.tts.Pronouncer;

import java.util.List;

@Tag(name = "Speech")
@RestController
@RequiredArgsConstructor
public class SpeechController {

    private final SpeechService speechService;

    @Operation(summary = "Server ovoz xizmati (TTS) sozlanganmi")
    @GetMapping("/api/speech/status")
    public SpeechStatusDto status() {
        return speechService.status();
    }

    @Operation(summary = "Matnni o'zbekcha va inglizcha talaffuz bo'laklariga ajratish")
    @PostMapping("/api/speech/segments")
    public List<Pronouncer.Segment> segments(@Valid @RequestBody SpeechSegmentsRequest request) {
        return Pronouncer.segments(request.text());
    }

    @Operation(summary = "Matnni mp3 ga aylantirish (brauzerda o'zbekcha ovoz bo'lmaganda)")
    @PostMapping(value = "/api/speech", produces = "audio/mpeg")
    public ResponseEntity<byte[]> speak(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody SpeechRequest request) {
        byte[] mp3 = speechService.synthesize(user.id(), request.text(), request.voice());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("audio/mpeg"))
                .cacheControl(CacheControl.noStore())
                .body(mp3);
    }
}
