package uz.javaprep.dto;

import java.util.List;

public record AudioStatusDto(Long lessonId, String voice, boolean ready, boolean canGenerate, List<String> voices) {
}
