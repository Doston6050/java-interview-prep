package uz.javaprep.ai;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.util.List;

@Configuration
public class AiConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RestClient aiRestClient(RestClient.Builder builder, AiProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Math.min(Integer.MAX_VALUE, Math.min(10_000, properties.timeout().toMillis())));
        factory.setReadTimeout((int) Math.min(Integer.MAX_VALUE, properties.timeout().toMillis()));
        return builder.requestFactory(factory).build();
    }

    @Bean
    public ClaudeProvider claudeProvider(ClaudeProperties claudeProperties, AiProperties properties) {
        return new ClaudeProvider(claudeProperties, properties.defaultCooldown());
    }

    @Bean
    public GeminiProvider geminiProvider(RestClient aiRestClient, AiProperties properties) {
        return new GeminiProvider(aiRestClient, properties.gemini(), properties.defaultCooldown());
    }

    @Bean
    public GroqProvider groqProvider(RestClient aiRestClient, AiProperties properties) {
        return new GroqProvider(aiRestClient, properties.groq(), properties.defaultCooldown());
    }

    @Bean
    public OpenRouterProvider openRouterProvider(RestClient aiRestClient, AiProperties properties) {
        return new OpenRouterProvider(aiRestClient, properties.openrouter(), properties.defaultCooldown());
    }

    @Bean
    public OllamaProvider ollamaProvider(RestClient aiRestClient, AiProperties properties) {
        return new OllamaProvider(aiRestClient, properties.ollama(), properties.defaultCooldown());
    }

    @Bean
    public FallbackAiRouter fallbackAiRouter(List<AiProvider> providers, AiProperties properties, Clock clock) {
        return new FallbackAiRouter(providers, properties, clock);
    }
}
