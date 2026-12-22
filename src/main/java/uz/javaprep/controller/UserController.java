package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.UserDto;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.UserService;

@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "Joriy foydalanuvchi")
    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal AuthUser user) {
        return userService.getById(user.id());
    }
}
