package uz.javaprep.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "Ism bo'sh bo'lmasligi kerak")
        @Size(min = 2, max = 100, message = "Ism 2 dan 100 tagacha belgidan iborat bo'lishi kerak") String fullName) {
}
