package uz.javaprep.dto;

import java.time.Instant;
import java.util.List;

public record LessonContentDto(Long lessonId, List<ContentBlock> blocks, String status, String provider, int version,
                               String contentHash, Instant updatedAt, boolean editedByAdmin) {
}
