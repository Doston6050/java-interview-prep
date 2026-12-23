package uz.javaprep.ai;

import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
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
    private final Map<String, Block> blocks = new ConcurrentHashMap<>();
    private volatile LastAnswer lastAnswer;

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
        List<String> failures = new ArrayList<>();
        for (AiProvider provider : providers) {
            if (!provider.isConfigured()) {
                continue;
            }
            Block block = blocks.get(provider.name());
            if (block != null && block.active(clock.instant())) {
                failures.add(provider.name() + ": " + block.reason());
                continue;
            }
            try {
                AiResponse response = provider.complete(request);
                blocks.remove(provider.name());
                lastAnswer = new LastAnswer(provider.name(), response.model(), clock.instant());
                return response;
            } catch (AiProviderException ex) {
                failures.add(provider.name() + ": " + register(provider.name(), ex));
            } catch (RuntimeException ex) {
                log.warn("AI provider {} failed: {}", provider.name(), ex.getMessage());
                failures.add(provider.name() + ": error");
            }
        }
        if (failures.isEmpty()) {
            throw new AiUnavailableException("AI xizmati sozlanmagan");
        }
        log.warn("No AI provider answered: {}", failures);
        throw new AiUnavailableException("AI xizmati hozircha mavjud emas, birozdan keyin urinib ko'ring");
    }

    private String register(String name, AiProviderException ex) {
        Instant now = clock.instant();
        switch (ex.getFailure()) {
            case RATE_LIMIT -> {
                return block(name, now.plus(orDefault(ex.getRetryAfter(), properties.defaultCooldown())), "limit tugadi");
            }
            case OVERLOADED -> {
                return block(name, now.plus(orDefault(ex.getRetryAfter(), properties.overloadCooldown())), "server band yoki xato");
            }
            case NO_CREDIT -> {
                return block(name, now.plus(properties.creditCooldown()), "balans yetarli emas");
            }
            case AUTH -> {
                blocks.put(name, new Block(null, "API kalit noto'g'ri yoki ruxsat yo'q"));
                log.error("AI provider {} rejected the API key and is disabled until restart: {}", name, ex.getMessage());
                return "API kalit noto'g'ri yoki ruxsat yo'q";
            }
            default -> {
                log.warn("AI provider {} failed: {}", name, ex.getMessage());
                return "error";
            }
        }
    }

    private String block(String name, Instant until, String reason) {
        blocks.put(name, new Block(until, reason));
        log.warn("AI provider {} skipped until {}: {}", name, until, reason);
        return reason;
    }

    private static Duration orDefault(Duration value, Duration fallback) {
        return value == null || value.isNegative() || value.isZero() ? fallback : value;
    }

    public List<ProviderStatus> status() {
        Instant now = clock.instant();
        LastAnswer last = lastAnswer;
        return providers.stream().map(p -> {
            boolean isLast = last != null && last.provider().equals(p.name());
            String lastModel = isLast ? last.model() : null;
            Instant lastAt = isLast ? last.at() : null;
            if (!p.isConfigured()) {
                return new ProviderStatus(p.name(), false, null, ProviderStatus.NO_KEY, null, isLast, lastModel, lastAt);
            }
            Block block = blocks.get(p.name());
            if (block != null && block.active(now)) {
                String state = block.until() == null ? ProviderStatus.DISABLED : ProviderStatus.COOLING;
                return new ProviderStatus(p.name(), true, block.until(), state, block.reason(), isLast, lastModel, lastAt);
            }
            return new ProviderStatus(p.name(), true, null, ProviderStatus.ACTIVE, null, isLast, lastModel, lastAt);
        }).toList();
    }

    private record Block(Instant until, String reason) {

        boolean active(Instant now) {
            return until == null || until.isAfter(now);
        }
    }

    private record LastAnswer(String provider, String model, Instant at) {
    }
}
