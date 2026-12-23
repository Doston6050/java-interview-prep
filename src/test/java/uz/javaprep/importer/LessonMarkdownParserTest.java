package uz.javaprep.importer;

import org.junit.jupiter.api.Test;
import uz.javaprep.ai.ContentBlockValidator;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.ContentBlock.BlockType;
import uz.javaprep.importer.LessonMarkdownParser.ParsedLessonContent;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LessonMarkdownParserTest {

    private static final String SOURCE = """
            ---
            module: 2
            lesson: 3
            title: Loops
            ---

            ## Kirish
            Birinchi paragraf.

            - bir
            - ikki

            ## Misol
            ```java For loop
            for (int i = 0; i < 3; i++) {
                System.out.println(i);
            }
            ```
            > 0, 1, 2 chiqaradi

            :::animation Stack va heap
            > Umumiy izoh
            step: Obyekt yaratiladi
            box stack "Stack" 5 5 30 50 primary
            circle obj "new User(\\"Ali\\")" 60 20 18 12 accent
            arrow ref stack obj "reference"
            step: Havola yo'qoladi
            circle obj "new User()" 60 20 18 12 muted
            :::

            Xulosa matni.
            """;

    @Test
    void parsesTextCodeAndAnimationBlocks() {
        ParsedLessonContent parsed = LessonMarkdownParser.parse(SOURCE, "t.md");

        assertThat(parsed.module()).isEqualTo(2);
        assertThat(parsed.lesson()).isEqualTo(3);
        assertThat(parsed.title()).isEqualTo("Loops");
        List<ContentBlock> blocks = ContentBlockValidator.normalize(parsed.blocks());
        assertThat(blocks).extracting(ContentBlock::type)
                .containsExactly(BlockType.TEXT, BlockType.CODE, BlockType.ANIMATION, BlockType.TEXT);
        assertThat(blocks.get(0).title()).isEqualTo("Kirish");
        assertThat(blocks.get(0).text()).isEqualTo("Birinchi paragraf.\n\n- bir\n- ikki");
        assertThat(blocks.get(1).title()).isEqualTo("For loop");
        assertThat(blocks.get(1).code()).startsWith("for (int i = 0;").endsWith("}");
        assertThat(blocks.get(1).caption()).isEqualTo("0, 1, 2 chiqaradi");
        ContentBlock anim = blocks.get(2);
        assertThat(anim.title()).isEqualTo("Stack va heap");
        assertThat(anim.caption()).isEqualTo("Umumiy izoh");
        assertThat(anim.steps()).hasSize(2);
        assertThat(anim.steps().get(0).items()).hasSize(3);
        assertThat(anim.steps().get(0).items().get(1).label()).isEqualTo("new User(\"Ali\")");
        assertThat(anim.steps().get(0).items().get(2).from()).isEqualTo("stack");
        assertThat(anim.steps().get(0).items().get(2).label()).isEqualTo("reference");
        assertThat(blocks.get(3).title()).isNull();
        assertThat(blocks.get(3).text()).isEqualTo("Xulosa matni.");
    }

    @Test
    void parsesCalloutBlocks() {
        String source = "---\nmodule: 1\nlesson: 1\n---\n## Class\nMatn.\n\n:::analogy\nUy chizmasi.\n:::\n\n"
                + ":::mistake\n- `==` bilan solishtirish\n:::\n\n:::interview Class nima?\nClass shablon.\n:::\n";
        List<ContentBlock> blocks = ContentBlockValidator.normalize(LessonMarkdownParser.parse(source, "t.md").blocks());

        assertThat(blocks).extracting(ContentBlock::type)
                .containsExactly(BlockType.TEXT, BlockType.ANALOGY, BlockType.MISTAKE, BlockType.INTERVIEW);
        assertThat(blocks.get(1).title()).isNull();
        assertThat(blocks.get(1).text()).isEqualTo("Uy chizmasi.");
        assertThat(blocks.get(2).text()).isEqualTo("- `==` bilan solishtirish");
        assertThat(blocks.get(3).title()).isEqualTo("Class nima?");
        assertThat(blocks.get(3).text()).isEqualTo("Class shablon.");
        assertThat(blocks).allMatch(b -> b.type().isTextual());
        assertThatThrownBy(() -> LessonMarkdownParser.parse("---\nmodule: 1\nlesson: 1\n---\n:::mistake\nyopilmagan\n", "t.md"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void headingDirectlyBeforeCodeBecomesCodeTitle() {
        ParsedLessonContent parsed = LessonMarkdownParser.parse("---\nmodule: 1\nlesson: 1\n---\n## Kod\n```java\nint a = 1;\n```\nMatn\n", "t.md");

        assertThat(parsed.blocks().get(0).title()).isEqualTo("Kod");
        assertThat(parsed.blocks().get(1).title()).isNull();
    }

    @Test
    void rejectsBrokenFiles() {
        assertThatThrownBy(() -> LessonMarkdownParser.parse("---\nmodule: x\nlesson: 1\n---\nMatn\n", "a.md"))
                .hasMessageContaining("module");
        assertThatThrownBy(() -> LessonMarkdownParser.parse("---\nmodule: 1\nlesson: 1\n---\n```java\nint a;\n", "b.md"))
                .hasMessageContaining("yopilmagan");
        assertThatThrownBy(() -> LessonMarkdownParser.parse("---\nmodule: 1\nlesson: 1\n---\n:::animation A\nbox a \"A\" 1 2 3 4\n:::\n", "c.md"))
                .hasMessageContaining("step");
    }
}
