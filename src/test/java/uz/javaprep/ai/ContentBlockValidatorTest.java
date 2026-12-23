package uz.javaprep.ai;

import org.junit.jupiter.api.Test;
import uz.javaprep.dto.AnimationItem;
import uz.javaprep.dto.AnimationStep;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.ContentBlock.BlockType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContentBlockValidatorTest {

    private static ContentBlock text(String t) {
        return new ContentBlock(BlockType.TEXT, null, t, null, null, null, null);
    }

    private static AnimationItem box(String id, double x) {
        return new AnimationItem(id, "box", id, x, 5.0, 20.0, 10.0, null, null, "accent");
    }

    @Test
    void normalizesValidBlocksAndClampsCoordinates() {
        AnimationItem far = new AnimationItem("b", "circle", "B", 500.0, -3.0, null, null, null, null, "rainbow");
        AnimationItem arrow = new AnimationItem("r", "ARROW", "ref", null, null, null, null, "a", "b", null);
        ContentBlock anim = new ContentBlock(BlockType.ANIMATION, "Heap", null, null, null, null,
                List.of(new AnimationStep("Birinchi qadam", List.of(box("a", 1), far, arrow))));
        ContentBlock code = new ContentBlock(BlockType.CODE, null, null, null, "int a = 1;", null, null);

        List<ContentBlock> result = ContentBlockValidator.normalize(List.of(text("Salom"), code, anim));

        assertThat(result.get(1).language()).isEqualTo("java");
        AnimationItem b = result.get(2).steps().get(0).items().get(1);
        assertThat(b.x()).isEqualTo(100.0);
        assertThat(b.y()).isEqualTo(0.0);
        assertThat(b.color()).isEqualTo("primary");
        assertThat(result.get(2).steps().get(0).items().get(2).kind()).isEqualTo("arrow");
    }

    @Test
    void rejectsBrokenBlocks() {
        assertThatThrownBy(() -> ContentBlockValidator.normalize(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ContentBlockValidator.normalize(List.of(new ContentBlock(BlockType.CODE, null, null, null, "x", null, null))))
                .hasMessageContaining("TEXT");
        assertThatThrownBy(() -> ContentBlockValidator.normalize(List.of(text(" "))))
                .isInstanceOf(IllegalArgumentException.class);

        AnimationItem badArrow = new AnimationItem("r", "arrow", null, null, null, null, null, "a", "missing", null);
        ContentBlock anim = new ContentBlock(BlockType.ANIMATION, "T", null, null, null, null,
                List.of(new AnimationStep("s", List.of(box("a", 1), badArrow))));
        assertThatThrownBy(() -> ContentBlockValidator.normalize(List.of(text("t"), anim))).hasMessageContaining("arrow");

        ContentBlock dup = new ContentBlock(BlockType.ANIMATION, "T", null, null, null, null,
                List.of(new AnimationStep("s", List.of(box("a", 1), box("a", 2)))));
        assertThatThrownBy(() -> ContentBlockValidator.normalize(List.of(text("t"), dup))).hasMessageContaining("takroriy");

        AnimationItem star = new AnimationItem("s", "star", null, 1.0, 1.0, 1.0, 1.0, null, null, null);
        ContentBlock unknown = new ContentBlock(BlockType.ANIMATION, "T", null, null, null, null,
                List.of(new AnimationStep("s", List.of(star))));
        assertThatThrownBy(() -> ContentBlockValidator.normalize(List.of(text("t"), unknown))).hasMessageContaining("kind");
    }
}
