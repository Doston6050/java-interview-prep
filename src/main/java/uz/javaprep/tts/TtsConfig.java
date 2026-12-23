package uz.javaprep.tts;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class TtsConfig {

    @Bean
    public TtsProvider ttsProvider(RestClient.Builder builder, TtsProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout((int) properties.timeout().toMillis());
        return new YandexTtsProvider(builder.clone().requestFactory(factory).build(), properties.yandex());
    }
}
