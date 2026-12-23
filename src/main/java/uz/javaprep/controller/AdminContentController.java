package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.GenerationJobDto;
import uz.javaprep.dto.LessonContentDto;
import uz.javaprep.dto.UpdateContentRequest;
import uz.javaprep.importer.LessonContentImporter;
import uz.javaprep.service.ContentGenerationJob;
import uz.javaprep.service.LessonContentService;

@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminContentController {

    private final LessonContentService contentService;
    private final ContentGenerationJob job;
    private final LessonContentImporter importer;

    @Operation(summary = "Lesson tushuntirishini AI orqali (qayta) yaratish")
    @PostMapping("/lessons/{id}/content/generate")
    public LessonContentDto generate(@PathVariable Long id) {
        return contentService.generate(id);
    }

    @Operation(summary = "Lesson tushuntirishini lessons/ papkasidagi fayldan qayta yuklash (admin tahriri ustidan yoziladi)")
    @PostMapping("/lessons/{id}/content/import")
    public LessonContentDto importFromFile(@PathVariable Long id) {
        return importer.importOne(id);
    }

    @Operation(summary = "Lesson tushuntirishini tahrirlash")
    @PutMapping("/lessons/{id}/content")
    public LessonContentDto update(@PathVariable Long id, @Valid @RequestBody UpdateContentRequest request) {
        return contentService.update(id, request.blocks());
    }

    @Operation(summary = "Tushuntirishi yo'q barcha lessonlar uchun fon rejimida generatsiya")
    @PostMapping("/content/generate-missing")
    public GenerationJobDto generateMissing() {
        return job.startMissing();
    }

    @Operation(summary = "Fon generatsiyasi holati")
    @GetMapping("/content/job")
    public GenerationJobDto jobState() {
        return job.state();
    }
}
