package uz.javaprep.ai;

import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;

public class OpenRouterProvider extends OpenAiCompatibleProvider {

    public OpenRouterProvider(RestClient restClient, AiProperties.Provider settings, Duration defaultCooldown) {
        super(restClient, settings, defaultCooldown, "https://openrouter.ai/api/v1", "meta-llama/llama-3.3-70b-instruct:free");
    }

    @Override
    public String name() {
        return "openrouter";
    }

    @Override
    protected boolean supportsJsonMode() {
        return false;
    }

    @Override
    protected Map<String, String> extraHeaders() {
        return Map.of("X-Title", "Java Interview Prep");
    }
}
