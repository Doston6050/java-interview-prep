package uz.javaprep.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import uz.javaprep.dto.ContentBlock;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class TopicExplainerTest {

    public static final String VALID = """
            {"blocks": [
              {"type": "text", "title": "Kirish", "text": "JVM bu virtual mashina."},
              {"type": "CODE", "code": "System.out.println(1);", "caption": "Chiqarish", "extra": true},
              {"type": "ANIMATION", "title": "Stack va Heap", "steps": [
                {"caption": "Obyekt yaratiladi", "items": [
                  {"id": "s", "kind": "box", "label": "Stack", "x": 5, "y": 5, "w": 30, "h": 50},
                  {"id": "o", "kind": "circle", "label": "obj", "x": 60, "y": 20},
                  {"id": "r", "kind": "arrow", "from": "s", "to": "o"}
                ]}
              ]}
            ]}
            """;

    private final FallbackAiRouter router = mock(FallbackAiRouter.class);
    private final TopicExplainer explainer = new TopicExplainer(router, new ObjectMapper());

    @Test
    void parsesBlocksOfAllTypes() {
        List<ContentBlock> blocks = explainer.parse(VALID);
        assertThat(blocks).extracting(ContentBlock::type)
                .containsExactly(ContentBlock.BlockType.TEXT, ContentBlock.BlockType.CODE, ContentBlock.BlockType.ANIMATION);
        assertThat(blocks.get(2).steps().get(0).items()).hasSize(3);
    }

    @Test
    void retriesThenSucceeds() {
        when(router.complete(any())).thenReturn(new AiResponse("{\"blocks\": []}", "a", "m"), new AiResponse(VALID, "b", "m"));
        TopicExplainer.Generated g = explainer.explain("1-modul", "Lesson 1", List.of("JVM nima?"));
        assertThat(g.provider()).isEqualTo("b");
        assertThat(g.blocks()).hasSize(3);
    }

    @Test
    void givesUpAfterTwoBadResponses() {
        when(router.complete(any())).thenReturn(new AiResponse("{\"blocks\": [{\"type\": \"VIDEO\"}]}", "a", "m"));
        assertThatThrownBy(() -> explainer.explain("m", "l", List.of("q"))).isInstanceOf(AiUnavailableException.class);
    }
}
