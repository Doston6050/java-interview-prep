package uz.javaprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.google")
public record GoogleProperties(String clientId) {

    public GoogleProperties {
        clientId = clientId == null || clientId.isBlank() ? null : clientId.strip();
    }

    public boolean enabled() {
        return clientId != null;
    }
}
