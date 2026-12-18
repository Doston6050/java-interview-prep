package uz.javaprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.import")
public record ImportProperties(String dir, boolean onStartup) {

    public ImportProperties {
        if (dir == null || dir.isBlank()) {
            dir = "questions";
        }
    }
}
