package uz.javaprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.password-reset")
public record PasswordResetProperties(String baseUrl, String mailFrom, Duration tokenTtl, int perEmailPerHour, int perIpPerHour) {

    public PasswordResetProperties {
        baseUrl = baseUrl == null || baseUrl.isBlank() ? "http://localhost:8080" : baseUrl.strip().replaceAll("/+$", "");
        mailFrom = mailFrom == null || mailFrom.isBlank() ? null : mailFrom.strip();
        if (tokenTtl == null) {
            tokenTtl = Duration.ofMinutes(30);
        }
        if (perEmailPerHour <= 0) {
            perEmailPerHour = 3;
        }
        if (perIpPerHour <= 0) {
            perIpPerHour = 10;
        }
    }
}
