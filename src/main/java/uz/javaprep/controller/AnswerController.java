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
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.AiQuotaDto;
import uz.javaprep.dto.AnswerRequest;
import uz.javaprep.dto.AttemptDto;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.AiQuotaService;
import uz.javaprep.service.AnswerService;

import java.util.List;

@Tag(name = "Answers")
@RestController
@RequiredArgsConstructor
public class AnswerController {

    private final AnswerService answerService;
    private final AiQuotaService quotaService;

    @Operation(summary = "Savolga javob berish va AI bahosini olish")
    @PostMapping("/api/questions/{id}/answer")
    public AttemptDto answer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody AnswerRequest request) {
        return answerService.answer(user, id, request.answer());
    }

    @Operation(summary = "Qo'shimcha (follow-up) savolga javob berish")
    @PostMapping("/api/attempts/{id}/follow-up")
    public AttemptDto followUp(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody AnswerRequest request) {
        return answerService.answerFollowUp(user, id, request.answer());
    }

    @Operation(summary = "Savol bo'yicha mening urinishlarim")
    @GetMapping("/api/questions/{id}/attempts")
    public List<AttemptDto> history(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return answerService.history(user, id);
    }

    @Operation(summary = "Bugungi AI limiti")
    @GetMapping("/api/ai/quota")
    public AiQuotaDto quota(@AuthenticationPrincipal AuthUser user) {
        return quotaService.quota(user);
    }
}
