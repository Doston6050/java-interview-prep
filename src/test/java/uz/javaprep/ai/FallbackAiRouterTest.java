package uz.javaprep.ai;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FallbackAiRouterTest {

    private final AiProperties properties = new AiProperties(List.of("a", "b", "c"), 10, Duration.ofSeconds(60), null, null, null, null, null);
    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private final AiRequest request = AiRequest.text(List.of(AiMessage.user("hi")), 100);

    @Test
    void usesFirstWorkingProviderInConfiguredOrder() {
        FakeProvider c = FakeProvider.ok("c");
        FakeProvider a = FakeProvider.ok("a");
        FallbackAiRouter router = new FallbackAiRouter(List.of(c, a), properties, clock);
        assertThat(router.complete(request).provider()).isEqualTo("a");
        assertThat(c.calls.get()).isZero();
    }

    @Test
    void fallsBackOnErrorAndSkipsUnconfigured() {
        FakeProvider a = FakeProvider.failing("a", new AiProviderException("a", "boom"));
        FakeProvider b = FakeProvider.unconfigured("b");
        FakeProvider c = FakeProvider.ok("c");
        FallbackAiRouter router = new FallbackAiRouter(List.of(a, b, c), properties, clock);
        assertThat(router.complete(request).provider()).isEqualTo("c");
        assertThat(b.calls.get()).isZero();
        router.complete(request);
        assertThat(a.calls.get()).isEqualTo(2);
    }

    @Test
    void rateLimitedProviderIsSkippedUntilReset() {
        FakeProvider a = FakeProvider.failing("a", new AiRateLimitException("a", Duration.ofSeconds(30)));
        FakeProvider b = FakeProvider.ok("b");
        FallbackAiRouter router = new FallbackAiRouter(List.of(a, b), properties, clock);

        assertThat(router.complete(request).provider()).isEqualTo("b");
        assertThat(router.complete(request).provider()).isEqualTo("b");
        assertThat(a.calls.get()).isEqualTo(1);
        assertThat(router.status().get(0).coolingDownUntil()).isEqualTo(Instant.parse("2026-01-01T00:00:30Z"));

        clock.advance(Duration.ofSeconds(31));
        router.complete(request);
        assertThat(a.calls.get()).isEqualTo(2);
    }

    @Test
    void throwsWhenNothingWorks() {
        FallbackAiRouter none = new FallbackAiRouter(List.of(FakeProvider.unconfigured("a")), properties, clock);
        assertThatThrownBy(() -> none.complete(request)).isInstanceOf(AiUnavailableException.class);
        assertThat(none.isAvailable()).isFalse();

        FallbackAiRouter failing = new FallbackAiRouter(List.of(FakeProvider.failing("a", new RuntimeException("x"))), properties, clock);
        assertThatThrownBy(() -> failing.complete(request)).isInstanceOf(AiUnavailableException.class);
    }

    static final class FakeProvider implements AiProvider {
        final String name;
        final boolean configured;
        final RuntimeException error;
        final AtomicInteger calls = new AtomicInteger();

        private FakeProvider(String name, boolean configured, RuntimeException error) {
            this.name = name;
            this.configured = configured;
            this.error = error;
        }

        static FakeProvider ok(String name) {
            return new FakeProvider(name, true, null);
        }

        static FakeProvider failing(String name, RuntimeException error) {
            return new FakeProvider(name, true, error);
        }

        static FakeProvider unconfigured(String name) {
            return new FakeProvider(name, false, null);
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public AiResponse complete(AiRequest request) {
            calls.incrementAndGet();
            if (error != null) {
                throw error;
            }
            return new AiResponse("ok", name, "m");
        }
    }

    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
