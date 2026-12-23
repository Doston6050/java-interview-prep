package uz.javaprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.session")
public record SessionProperties(Duration idleTimeout) {

    public SessionProperties {
        if (idleTimeout == null || idleTimeout.isZero() || idleTimeout.isNegative()) {
            idleTimeout = Duration.ofMinutes(30);
        }
    }
}
