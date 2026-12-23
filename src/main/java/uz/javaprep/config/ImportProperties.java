package uz.javaprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.import")
public record ImportProperties(String dir, boolean onStartup, String lessonsDir) {

    public ImportProperties {
        if (lessonsDir == null || lessonsDir.isBlank()) {
            lessonsDir = "lessons";
        }
        if (dir == null || dir.isBlank()) {
            dir = "questions";
        }
    }
}
