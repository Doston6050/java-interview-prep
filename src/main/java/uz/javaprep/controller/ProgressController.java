package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.ProgressDto;
import uz.javaprep.dto.QuestionScoreDto;
import uz.javaprep.dto.ReviewItemDto;
import uz.javaprep.dto.StatsDto;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.ProgressService;
import uz.javaprep.service.ReviewService;

import java.util.List;

@Tag(name = "Progress")
@RestController
@RequiredArgsConstructor
public class ProgressController {

    private final ProgressService progressService;
    private final ReviewService reviewService;

    @Operation(summary = "Modullar bo'yicha progress")
    @GetMapping("/api/progress/modules")
    public List<ProgressDto> modules(@AuthenticationPrincipal AuthUser user) {
        return progressService.modules(user);
    }

    @Operation(summary = "Modul lessonlari bo'yicha progress")
    @GetMapping("/api/progress/modules/{id}/lessons")
    public List<ProgressDto> lessons(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return progressService.lessons(user, id);
    }

    @Operation(summary = "Lesson savollari bo'yicha eng yaxshi ballar")
    @GetMapping("/api/progress/lessons/{id}/questions")
    public List<QuestionScoreDto> questionScores(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return progressService.questionScores(user, id);
    }

    @Operation(summary = "Takrorlash vaqti kelgan savollar")
    @GetMapping("/api/review/due")
    public List<ReviewItemDto> due(@AuthenticationPrincipal AuthUser user, @RequestParam(defaultValue = "20") int limit) {
        return reviewService.due(user, limit);
    }

    @Operation(summary = "Mening statistikam")
    @GetMapping("/api/stats/me")
    public StatsDto stats(@AuthenticationPrincipal AuthUser user) {
        return progressService.stats(user);
    }
}
