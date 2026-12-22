package uz.javaprep.ai;

import org.springframework.http.HttpStatus;
import uz.javaprep.exception.ApiException;

public class AiUnavailableException extends ApiException {

    public AiUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message);
    }
}
