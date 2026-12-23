package uz.javaprep.dto;

public record AuthConfigDto(String googleClientId, long idleTimeoutSeconds) {
}
