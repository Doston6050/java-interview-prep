package uz.javaprep.dto;

import java.time.Instant;

public record GenerationJobDto(boolean running, int total, int done, int failed, Instant startedAt, Instant finishedAt, String lastError) {
}
