package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.config.GoogleProperties;
import uz.javaprep.config.SessionProperties;
import uz.javaprep.dto.AuthConfigDto;
import uz.javaprep.dto.ForgotPasswordRequest;
import uz.javaprep.dto.GoogleLoginRequest;
import uz.javaprep.dto.LoginRequest;
import uz.javaprep.dto.MessageDto;
import uz.javaprep.dto.RefreshRequest;
import uz.javaprep.dto.RegisterRequest;
import uz.javaprep.dto.ResetPasswordRequest;
import uz.javaprep.dto.TokenResponse;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.AuthService;
import uz.javaprep.service.PasswordResetService;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final GoogleProperties googleProperties;
    private final PasswordResetService passwordResetService;
    private final SessionProperties sessionProperties;

    @Operation(summary = "Ro'yxatdan o'tish")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(summary = "Kirish")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Kirish sozlamalari (Google client id)")
    @GetMapping("/config")
    public AuthConfigDto config() {
        return new AuthConfigDto(googleProperties.clientId(), sessionProperties.idleTimeout().toSeconds());
    }

    @Operation(summary = "Google orqali kirish")
    @PostMapping("/google")
    public TokenResponse google(@Valid @RequestBody GoogleLoginRequest request) {
        return authService.googleLogin(request.credential());
    }

    @Operation(summary = "Parolni unutdim", description = "Email ro'yxatdan o'tgan bo'lsa, tiklash havolasi yuboriladi. Javob har doim bir xil")
    @PostMapping("/password/forgot")
    public MessageDto forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        passwordResetService.requestReset(request.email(), http.getRemoteAddr());
        return new MessageDto("Agar bu email ro'yxatdan o'tgan bo'lsa, parolni tiklash havolasi yuborildi");
    }

    @Operation(summary = "Havola orqali yangi parol o'rnatish")
    @PostMapping("/password/reset")
    public MessageDto resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.token(), request.newPassword());
        return new MessageDto("Parol yangilandi. Endi yangi parol bilan kiring");
    }

    @Operation(summary = "Access tokenni yangilash")
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @Operation(summary = "Chiqish")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
    }

    @Operation(summary = "Foydalanuvchi faolligini qayd etish", description = "Sessiyaning harakatsizlik taymerini yangilaydi")
    @PostMapping("/activity")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activity(@AuthenticationPrincipal AuthUser user) {
        authService.recordActivity(user);
    }
}
