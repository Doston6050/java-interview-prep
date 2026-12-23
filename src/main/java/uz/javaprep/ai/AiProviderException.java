package uz.javaprep.ai;

import lombok.Getter;

import java.time.Duration;

@Getter
public class AiProviderException extends RuntimeException {

    private final String provider;
    private final AiFailure failure;
    private final Duration retryAfter;

    public AiProviderException(String provider, String message) {
        this(provider, message, AiFailure.ERROR, null, null);
    }

    public AiProviderException(String provider, String message, Throwable cause) {
        this(provider, message, AiFailure.ERROR, null, cause);
    }

    public AiProviderException(String provider, String message, AiFailure failure, Duration retryAfter, Throwable cause) {
        super(provider + ": " + message, cause);
        this.provider = provider;
        this.failure = failure == null ? AiFailure.ERROR : failure;
        this.retryAfter = retryAfter;
    }
}
