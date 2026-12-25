package uz.javaprep.service;

import org.junit.jupiter.api.Test;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.ContentBlock.BlockType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerExtractorTest {

    private static ContentBlock block(BlockType type, String title, String text) {
        return new ContentBlock(type, title, text, null, null, null, null);
    }

    private final List<ContentBlock> blocks = List.of(
            block(BlockType.TEXT, "ArrayList nima?", "Dinamik massiv."),
            block(BlockType.INTERVIEW, "ArrayList nima?", "ArrayList - o'lchami o'sadigan ro'yxat."),
            block(BlockType.TEXT, "ArrayList va Array farqi", "Uzun tushuntirish."),
            block(BlockType.INTERVIEW, "ArrayList bilan Array o'rtasidagi farq?", "Array o'lchami qat'iy, ArrayList o'sadi."),
            block(BlockType.INTERVIEW, "Hashtable'da hashCode() va equals() kontraktini buzmaslik kerakmi?", "Ha, buzilsa kalit topilmaydi."));

    @Test
    void picksTheInterviewBlockThatMatchesTheQuestion() {
        assertThat(AnswerExtractor.find(blocks, "ArrayList bilan Array ni o'rtasidagi farq ?", 5, 9).text())
                .isEqualTo("Array o'lchami qat'iy, ArrayList o'sadi.");
        assertThat(AnswerExtractor.find(blocks, "ArrayList nima ?", 0, 9).text())
                .isEqualTo("ArrayList - o'lchami o'sadigan ro'yxat.");
        assertThat(AnswerExtractor.find(blocks, "HashTabledan foydalanganimizda hashCode() va equals() contractlarni buzmasligimiz kerak ?", 2, 9).text())
                .isEqualTo("Ha, buzilsa kalit topilmaydi.");
    }

    @Test
    void returnsNothingWhenNoBlockFits() {
        assertThat(AnswerExtractor.find(blocks, "Vector nima uchun deprecated ?", 3, 9)).isNull();
        assertThat(AnswerExtractor.find(List.of(), "ArrayList nima ?", 0, 1)).isNull();
    }

    @Test
    void shortensLongAnswersAtASentenceEnd() {
        String text = "Birinchi gap. ".repeat(100);
        String shortened = AnswerExtractor.shorten(text);
        assertThat(shortened.length()).isLessThanOrEqualTo(900);
        assertThat(shortened).endsWith(".");
    }
}
