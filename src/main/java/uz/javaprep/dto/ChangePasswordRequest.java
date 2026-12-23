package uz.javaprep.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @Size(max = 72) String currentPassword,
        @NotBlank(message = "Yangi parolni kiriting")
        @Size(min = 8, max = 72, message = "Parol 8 dan 72 tagacha belgidan iborat bo'lishi kerak") String newPassword) {
}
