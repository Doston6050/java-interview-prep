package uz.javaprep.ai;

import java.time.Instant;

public record ProviderStatus(String name, boolean configured, Instant coolingDownUntil, String state, String reason,
                             boolean lastUsed, String lastModel, Instant lastUsedAt) {

    public static final String ACTIVE = "ACTIVE";
    public static final String COOLING = "COOLING";
    public static final String DISABLED = "DISABLED";
    public static final String NO_KEY = "NO_KEY";
}
