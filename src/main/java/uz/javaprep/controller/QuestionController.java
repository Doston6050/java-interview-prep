package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.QuestionDetailDto;
import uz.javaprep.service.ContentService;

@Tag(name = "Questions")
@RestController
@RequestMapping("/api/questions")
@RequiredArgsConstructor
public class QuestionController {

    private final ContentService contentService;

    @Operation(summary = "Tasodifiy savol")
    @GetMapping("/random")
    public QuestionDetailDto random(@RequestParam(required = false) Long moduleId) {
        return contentService.randomQuestion(moduleId);
    }

    @Operation(summary = "Savol")
    @GetMapping("/{id}")
    public QuestionDetailDto get(@PathVariable Long id) {
        return contentService.getQuestion(id);
    }
}
