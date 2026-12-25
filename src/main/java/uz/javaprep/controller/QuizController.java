package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.QuizDto;
import uz.javaprep.dto.QuizResultDto;
import uz.javaprep.dto.QuizSubmitRequest;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.QuizService;

@Tag(name = "Quiz")
@RestController
@RequestMapping("/api/lessons/{id}/quiz")
@RequiredArgsConstructor
public class QuizController {

    private final QuizService quizService;

    @Operation(summary = "Dars oxiridagi mini-test")
    @GetMapping
    public QuizDto get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return quizService.get(user, id);
    }

    @Operation(summary = "Mini-test javoblarini tekshirish")
    @PostMapping
    public QuizResultDto submit(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody QuizSubmitRequest request) {
        return quizService.submit(user, id, request.answers());
    }
}
