package uz.javaprep.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.javaprep.ai.FallbackAiRouter;
import uz.javaprep.ai.ProviderStatus;

import java.util.List;

@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin/ai")
@RequiredArgsConstructor
public class AdminAiController {

    private final FallbackAiRouter router;

    @Operation(summary = "AI provayderlar holati")
    @GetMapping("/status")
    public List<ProviderStatus> status() {
        return router.status();
    }
}
