package uz.javaprep.ai;

import org.springframework.web.client.RestClient;

import java.time.Duration;

public class GroqProvider extends OpenAiCompatibleProvider {

    public GroqProvider(RestClient restClient, AiProperties.Provider settings, Duration defaultCooldown) {
        super(restClient, settings, defaultCooldown, "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile");
    }

    @Override
    public String name() {
        return "groq";
    }
}
