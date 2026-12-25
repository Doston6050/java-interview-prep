package uz.javaprep.importer;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuizMarkdownParserTest {

    private static String item(String question, String code) {
        return "## " + question + "\n" + code + "- [ ] a\n- [x] b\n- [ ] c\n> izoh " + question + "\n\n";
    }

    @Test
    void parsesFiveItemsWithCodeAnswerAndExplanation() {
        String md = "# 2.4\n\n" + item("Q1", "```java\nSystem.out.print(1);\n```\n") + item("Q2", "")
                + item("Q3", "```sql\nselect 1;\n```\n") + item("Q4", "") + item("Q5", "");
        QuizMarkdownParser.Quiz quiz = QuizMarkdownParser.parse(md, "t.md");
        assertThat(quiz.module()).isEqualTo(2);
        assertThat(quiz.lesson()).isEqualTo(4);
        assertThat(quiz.items()).hasSize(5);
        assertThat(quiz.items().get(0).isOutput()).isTrue();
        assertThat(quiz.items().get(0).code()).isEqualTo("System.out.print(1);");
        assertThat(quiz.items().get(2).language()).isEqualTo("sql");
        assertThat(quiz.items().get(2).isOutput()).isFalse();
        assertThat(quiz.items().get(1).answer()).isEqualTo(1);
        assertThat(quiz.items().get(1).options()).containsExactly("a", "b", "c");
        assertThat(quiz.items().get(4).explanation()).isEqualTo("izoh Q5");
    }

    @Test
    void rejectsWrongItemCountAndMissingOrDoubleAnswers() {
        String four = "# 1.1\n" + item("A", "") + item("B", "") + item("C", "") + item("D", "");
        assertThatThrownBy(() -> QuizMarkdownParser.parse(four, "t.md")).isInstanceOf(IllegalArgumentException.class);
        String noAnswer = "# 1.1\n" + item("A", "").replace("[x]", "[ ]") + item("B", "") + item("C", "") + item("D", "") + item("E", "");
        assertThatThrownBy(() -> QuizMarkdownParser.parse(noAnswer, "t.md")).isInstanceOf(IllegalArgumentException.class);
        String twoAnswers = "# 1.1\n" + item("A", "").replace("- [ ] a", "- [x] a") + item("B", "") + item("C", "") + item("D", "") + item("E", "");
        assertThatThrownBy(() -> QuizMarkdownParser.parse(twoAnswers, "t.md")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> QuizMarkdownParser.parse("1.1\n", "t.md")).isInstanceOf(IllegalArgumentException.class);
    }
}
