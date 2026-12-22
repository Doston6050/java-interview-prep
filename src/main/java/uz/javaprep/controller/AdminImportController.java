package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.importer.ImportReport;
import uz.javaprep.importer.QuestionImporter;

@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin/import")
@RequiredArgsConstructor
public class AdminImportController {

    private final QuestionImporter importer;

    @Operation(summary = "questions/ papkasidan savollarni qayta yuklash")
    @PostMapping
    public ImportReport reimport() {
        return importer.importAll();
    }
}
