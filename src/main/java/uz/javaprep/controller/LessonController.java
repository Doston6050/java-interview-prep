package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.LessonDetailDto;
import uz.javaprep.service.ContentService;

@Tag(name = "Lessons")
@RestController
@RequestMapping("/api/lessons")
@RequiredArgsConstructor
public class LessonController {

    private final ContentService contentService;

    @Operation(summary = "Lesson va uning savollari")
    @GetMapping("/{id}")
    public LessonDetailDto get(@PathVariable Long id) {
        return contentService.getLesson(id);
    }
}
