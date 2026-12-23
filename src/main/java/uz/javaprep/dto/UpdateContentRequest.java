package uz.javaprep.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record UpdateContentRequest(@NotEmpty List<ContentBlock> blocks) {
}
