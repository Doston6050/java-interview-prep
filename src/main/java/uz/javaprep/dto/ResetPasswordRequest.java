package uz.javaprep.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Havola yaroqsiz") @Size(max = 128) String token,
        @NotBlank(message = "Yangi parolni kiriting")
        @Size(min = 8, max = 72, message = "Parol 8 dan 72 tagacha belgidan iborat bo'lishi kerak") String newPassword) {
}
