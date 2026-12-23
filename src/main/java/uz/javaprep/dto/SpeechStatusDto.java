package uz.javaprep.dto;

import java.util.List;

public record SpeechStatusDto(boolean configured, String defaultVoice, List<String> voices) {
}
