package uz.javaprep.importer;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import uz.javaprep.config.ImportProperties;

@Component
@RequiredArgsConstructor
public class StartupImportRunner implements ApplicationRunner {

    private final ImportProperties properties;
    private final QuestionImporter importer;
    private final LessonContentImporter lessonImporter;

    @Override
    public void run(ApplicationArguments args) {
        if (properties.onStartup()) {
            importer.importAll();
            lessonImporter.importAll();
        }
    }
}
