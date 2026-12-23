package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.dto.AnswerRequest;
import uz.javaprep.dto.AttemptDto;
import uz.javaprep.dto.MockInterviewDto;
import uz.javaprep.dto.StartMockRequest;
import uz.javaprep.security.AuthUser;
import uz.javaprep.service.MockInterviewService;

import java.util.List;

@Tag(name = "Mock interview")
@RestController
@RequestMapping("/api/mock-interviews")
@RequiredArgsConstructor
public class MockInterviewController {

    private final MockInterviewService service;

    @Operation(summary = "Mock intervyuni boshlash")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MockInterviewDto start(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody StartMockRequest request) {
        return service.start(user, request.moduleId(), request.count());
    }

    @Operation(summary = "Mening mock intervyularim")
    @GetMapping
    public List<MockInterviewDto> list(@AuthenticationPrincipal AuthUser user) {
        return service.list(user);
    }

    @Operation(summary = "Mock intervyu")
    @GetMapping("/{id}")
    public MockInterviewDto get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return service.get(user, id);
    }

    @Operation(summary = "Mock intervyu savoliga javob")
    @PostMapping("/{id}/questions/{orderNo}/answer")
    public AttemptDto answer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @PathVariable int orderNo,
                             @Valid @RequestBody AnswerRequest request) {
        return service.answer(user, id, orderNo, request.answer());
    }

    @Operation(summary = "Mock intervyuni yakunlash")
    @PostMapping("/{id}/finish")
    public MockInterviewDto finish(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return service.finish(user, id);
    }
}
