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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.FlashcardDto;
import uz.javaprep.dto.FlashcardRateRequest;
import uz.javaprep.dto.FlashcardRatingDto;
import uz.javaprep.dto.Top100ItemDto;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.FlashcardService;
import uz.javaprep.service.ReviewService;
import uz.javaprep.service.Top100Service;

import java.util.List;

@Tag(name = "Study")
@RestController
@RequiredArgsConstructor
public class StudyController {

    private final Top100Service top100Service;
    private final FlashcardService flashcardService;
    private final ReviewService reviewService;

    @Operation(summary = "Intervyuda eng ko'p so'raladigan 100 savol")
    @GetMapping("/api/top100")
    public List<Top100ItemDto> top100(@AuthenticationPrincipal AuthUser user) {
        return top100Service.list(user);
    }

    @Operation(summary = "Flashcard to'plami: top100, due, module yoki lesson")
    @GetMapping("/api/flashcards")
    public List<FlashcardDto> deck(@AuthenticationPrincipal AuthUser user, @RequestParam String deck,
                                   @RequestParam(required = false) Long id) {
        return flashcardService.deck(user, deck, id);
    }

    @Operation(summary = "Flashcard bahosi takrorlash jadvaliga yoziladi")
    @PostMapping("/api/flashcards/{questionId}/rate")
    public FlashcardRatingDto rate(@AuthenticationPrincipal AuthUser user, @PathVariable Long questionId,
                                   @Valid @RequestBody FlashcardRateRequest request) {
        return reviewService.rate(user, questionId, request.rating());
    }
}
