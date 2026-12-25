package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.PlanDto;
import uz.javaprep.dto.PlanRequest;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.PlanService;

@Tag(name = "Kunlik reja")
@RestController
@RequestMapping("/api/plan")
@RequiredArgsConstructor
public class PlanController {

    private final PlanService planService;

    @Operation(summary = "Bugungi reja va intervyugacha progress")
    @GetMapping
    public PlanDto get(@AuthenticationPrincipal AuthUser user) {
        return planService.get(user);
    }

    @Operation(summary = "Intervyu sanasi, kunlik vaqt va dam olish kunlarini saqlash")
    @PutMapping
    public PlanDto save(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody PlanRequest request) {
        return planService.save(user, request);
    }

    @Operation(summary = "Rejani o'chirish")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user) {
        planService.delete(user);
    }
}
