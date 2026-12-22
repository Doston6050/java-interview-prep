package uz.javaprep.ai;

import lombok.Getter;

@Getter
public class AiProviderException extends RuntimeException {

    private final String provider;

    public AiProviderException(String provider, String message) {
        super(provider + ": " + message);
        this.provider = provider;
    }

    public AiProviderException(String provider, String message, Throwable cause) {
        super(provider + ": " + message, cause);
        this.provider = provider;
    }
}
