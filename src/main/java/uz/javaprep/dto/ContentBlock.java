package uz.javaprep.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContentBlock(BlockType type, String title, String text, String language, String code, String caption,
                           List<AnimationStep> steps) {

    public enum BlockType {
        TEXT,
        CODE,
        ANIMATION,
        ANALOGY,
        MISTAKE,
        INTERVIEW;

        public boolean isTextual() {
            return this == TEXT || this == ANALOGY || this == MISTAKE || this == INTERVIEW;
        }
    }
}
