package uz.javaprep.ai;

import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class FallbackAiRouter {

    private final List<AiProvider> providers;
    private final AiProperties properties;
    private final Clock clock;
    private final Map<String, Instant> cooldowns = new ConcurrentHashMap<>();

    public FallbackAiRouter(List<AiProvider> providers, AiProperties properties, Clock clock) {
        List<String> order = properties.providerOrder();
        this.providers = providers.stream()
                .filter(p -> order.contains(p.name()))
                .sorted(Comparator.comparingInt(p -> order.indexOf(p.name())))
                .toList();
        this.properties = properties;
        this.clock = clock;
    }

    public boolean isAvailable() {
        return providers.stream().anyMatch(AiProvider::isConfigured);
    }

    public AiResponse complete(AiRequest request) {
        Instant now = clock.instant();
        List<String> failures = new ArrayList<>();
        for (AiProvider provider : providers) {
            if (!provider.isConfigured()) {
                continue;
            }
            Instant until = cooldowns.get(provider.name());
            if (until != null && until.isAfter(now)) {
                failures.add(provider.name() + ": cooling down");
                continue;
            }
            try {
                AiResponse response = provider.complete(request);
                cooldowns.remove(provider.name());
                return response;
            } catch (AiRateLimitException ex) {
                Instant resetAt = clock.instant().plus(ex.getRetryAfter() == null ? properties.defaultCooldown() : ex.getRetryAfter());
                cooldowns.put(provider.name(), resetAt);
                log.warn("AI provider {} hit its limit, skipped until {}", provider.name(), resetAt);
                failures.add(provider.name() + ": rate limit");
            } catch (RuntimeException ex) {
                log.warn("AI provider {} failed: {}", provider.name(), ex.getMessage());
                failures.add(provider.name() + ": error");
            }
        }
        if (failures.isEmpty()) {
            throw new AiUnavailableException("AI xizmati sozlanmagan");
        }
        throw new AiUnavailableException("AI xizmati hozircha mavjud emas, birozdan keyin urinib ko'ring");
    }

    public List<ProviderStatus> status() {
        Instant now = clock.instant();
        return providers.stream().map(p -> {
            Instant until = cooldowns.get(p.name());
            return new ProviderStatus(p.name(), p.isConfigured(), until != null && until.isAfter(now) ? until : null);
        }).toList();
    }
}
