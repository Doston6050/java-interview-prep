package uz.javaprep.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;
import uz.javaprep.config.PasswordResetProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class PasswordResetMailerTest {

    private final PasswordResetProperties properties = new PasswordResetProperties(null, null, null, 0, 0);

    @Test
    void notConfiguredMailerOnlyLogs() {
        JavaMailSender sender = mock(JavaMailSender.class);
        StaticListableBeanFactory factory = new StaticListableBeanFactory();
        factory.addBean("mailSender", sender);
        PasswordResetMailer mailer = new PasswordResetMailer(factory.getBeanProvider(JavaMailSender.class), properties, " ");
        assertThat(mailer.configured()).isFalse();
        assertThatCode(() -> mailer.send("a@test.uz", "Ali", "http://localhost:8080/#/reset-password?token=x")).doesNotThrowAnyException();
        verifyNoInteractions(sender);
    }

    @Test
    void htmlEscapesUserData() {
        PasswordResetMailer mailer = new PasswordResetMailer(new StaticListableBeanFactory().getBeanProvider(JavaMailSender.class), properties, "");
        String html = mailer.html("<script>x</script>", "http://localhost:8080/#/reset-password?token=a&b");
        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;").contains("token=a&amp;b").contains("30 daqiqa");
        assertThat(mailer.text("Ali", "LINK")).contains("Salom, Ali!").contains("LINK");
    }

    @Test
    void defaultsAreApplied() {
        assertThat(properties.baseUrl()).isEqualTo("http://localhost:8080");
        assertThat(properties.tokenTtl()).isEqualTo(Duration.ofMinutes(30));
        assertThat(properties.perEmailPerHour()).isEqualTo(3);
        assertThat(new PasswordResetProperties("https://site.uz/", null, null, 0, 0).baseUrl()).isEqualTo("https://site.uz");
    }

    @Test
    void rateLimiterWindowSlides() {
        MutableClock clock = new MutableClock();
        RequestRateLimiter limiter = new RequestRateLimiter(clock);
        Duration hour = Duration.ofHours(1);
        assertThat(limiter.tryAcquire("k", 2, hour)).isTrue();
        assertThat(limiter.tryAcquire("k", 2, hour)).isTrue();
        assertThat(limiter.tryAcquire("k", 2, hour)).isFalse();
        assertThat(limiter.tryAcquire("other", 2, hour)).isTrue();
        clock.now = clock.now.plus(Duration.ofMinutes(61));
        assertThat(limiter.tryAcquire("k", 2, hour)).isTrue();
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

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
