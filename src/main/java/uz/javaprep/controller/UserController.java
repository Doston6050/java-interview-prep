package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.ChangePasswordRequest;
import uz.javaprep.dto.ProfileDto;
import uz.javaprep.dto.TokenResponse;
import uz.javaprep.dto.UpdateProfileRequest;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.AuthService;
import uz.javaprep.service.UserService;

@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    @Operation(summary = "Joriy foydalanuvchi profili")
    @GetMapping("/me")
    public ProfileDto me(@AuthenticationPrincipal AuthUser user) {
        return userService.profile(user.id());
    }

    @Operation(summary = "Profilni tahrirlash (ism)")
    @PatchMapping("/me")
    public ProfileDto update(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(user.id(), request);
    }

    @Operation(summary = "Parolni o'zgartirish yoki o'rnatish", description = "Boshqa qurilmalardagi sessiyalar yopiladi, yangi tokenlar qaytariladi")
    @PostMapping("/me/password")
    public TokenResponse changePassword(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(user.id(), request);
    }
}
