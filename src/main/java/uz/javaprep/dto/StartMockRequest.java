package uz.javaprep.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record StartMockRequest(Long moduleId, @Min(3) @Max(20) Integer count) {
}
