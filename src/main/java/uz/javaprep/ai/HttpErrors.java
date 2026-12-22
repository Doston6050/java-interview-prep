package uz.javaprep.ai;

import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class HttpErrors {

    private static final Pattern RETRY_DELAY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"(\\d+(?:\\.\\d+)?)s\"");

    private HttpErrors() {
    }

    static RuntimeException translate(String provider, RestClientResponseException ex, Duration defaultCooldown) {
        int status = ex.getStatusCode().value();
        if (status == 429) {
            return new AiRateLimitException(provider, retryAfter(ex, defaultCooldown));
        }
        String body = ex.getResponseBodyAsString();
        String snippet = body.length() > 300 ? body.substring(0, 300) : body;
        return new AiProviderException(provider, "HTTP " + status + " " + snippet, ex);
    }

    static Duration retryAfter(RestClientResponseException ex, Duration defaultCooldown) {
        HttpHeaders headers = ex.getResponseHeaders();
        if (headers != null) {
            String value = headers.getFirst(HttpHeaders.RETRY_AFTER);
            if (value != null) {
                try {
                    return Duration.ofSeconds(Math.max(1, (long) Double.parseDouble(value.strip())));
                } catch (NumberFormatException ignored) {
                    return defaultCooldown;
                }
            }
        }
        Matcher m = RETRY_DELAY.matcher(ex.getResponseBodyAsString());
        if (m.find()) {
            return Duration.ofSeconds(Math.max(1, (long) Math.ceil(Double.parseDouble(m.group(1)))));
        }
        return defaultCooldown;
    }
}
