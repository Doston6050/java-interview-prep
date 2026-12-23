package uz.javaprep.ai;

import java.time.Duration;

public class AiRateLimitException extends AiProviderException {

    public AiRateLimitException(String provider, Duration retryAfter) {
        super(provider, "rate limit reached", AiFailure.RATE_LIMIT, retryAfter, null);
    }
}
