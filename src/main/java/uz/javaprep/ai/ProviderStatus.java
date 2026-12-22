package uz.javaprep.ai;

import java.time.Instant;

public record ProviderStatus(String name, boolean configured, Instant coolingDownUntil) {
}
