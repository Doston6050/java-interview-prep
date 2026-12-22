package uz.javaprep.dto;

import java.util.List;

public record ModuleDetailDto(Long id, Integer orderNo, String title, List<LessonSummaryDto> lessons) {
}
