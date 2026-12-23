package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.LessonContentDto;
import uz.javaprep.dto.TutorMessageDto;
import uz.javaprep.dto.TutorRequest;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.LessonContentService;
import uz.javaprep.service.TutorService;

import java.util.List;

@Tag(name = "Lessons")
@RestController
@RequiredArgsConstructor
public class LessonContentController {

    private final LessonContentService contentService;
    private final TutorService tutorService;

    @Operation(summary = "Lesson tushuntirishi (matn, kod va animatsiya bloklari)")
    @GetMapping("/api/lessons/{id}/content")
    public LessonContentDto content(@PathVariable Long id) {
        return contentService.get(id);
    }

    @Operation(summary = "\"Tushunmadim\" chatiga savol yuborish")
    @PostMapping("/api/lessons/{id}/tutor")
    public List<TutorMessageDto> ask(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody TutorRequest request) {
        return tutorService.ask(user, id, request.questionId(), request.message());
    }

    @Operation(summary = "\"Tushunmadim\" chat tarixi")
    @GetMapping("/api/lessons/{id}/tutor")
    public List<TutorMessageDto> history(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return tutorService.history(user, id);
    }

    @Operation(summary = "\"Tushunmadim\" chat tarixini tozalash")
    @DeleteMapping("/api/lessons/{id}/tutor")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        tutorService.clear(user, id);
    }
}
