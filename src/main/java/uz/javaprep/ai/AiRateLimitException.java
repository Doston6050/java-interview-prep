package uz.javaprep.ai;

import lombok.Getter;

import java.time.Duration;

@Getter
public class AiRateLimitException extends AiProviderException {

    private final Duration retryAfter;

    public AiRateLimitException(String provider, Duration retryAfter) {
        super(provider, "rate limit reached");
        this.retryAfter = retryAfter;
    }
}
