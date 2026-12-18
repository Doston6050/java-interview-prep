package uz.javaprep;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import uz.javaprep.importer.ImportReport;
import uz.javaprep.importer.QuestionImporter;
import uz.javaprep.repository.CourseModuleRepository;
import uz.javaprep.repository.QuestionRepository;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JavaInterviewPrepApplicationTests {

    @Autowired
    private CourseModuleRepository moduleRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private QuestionImporter importer;

    @Test
    void contextLoadsAndQuestionsAreImported() {
        assertThat(moduleRepository.count()).isEqualTo(10);
        long questions = questionRepository.count();
        assertThat(questions).isGreaterThan(500);

        ImportReport again = importer.importAll();
        assertThat(again.modules()).isEqualTo(10);
        assertThat(questionRepository.count()).isEqualTo(questions);
    }
}
