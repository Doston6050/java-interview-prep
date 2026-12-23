package uz.javaprep.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "Emailni kiriting") @Email(message = "Email noto'g'ri") @Size(max = 255) String email) {
}
