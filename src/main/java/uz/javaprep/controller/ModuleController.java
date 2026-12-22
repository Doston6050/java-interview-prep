package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.ModuleDetailDto;
import uz.javaprep.dto.ModuleSummaryDto;
import uz.javaprep.service.ContentService;

import java.util.List;

@Tag(name = "Modules")
@RestController
@RequestMapping("/api/modules")
@RequiredArgsConstructor
public class ModuleController {

    private final ContentService contentService;

    @Operation(summary = "Barcha modullar")
    @GetMapping
    public List<ModuleSummaryDto> list() {
        return contentService.listModules();
    }

    @Operation(summary = "Modul va uning lessonlari")
    @GetMapping("/{id}")
    public ModuleDetailDto get(@PathVariable Long id) {
        return contentService.getModule(id);
    }
}
