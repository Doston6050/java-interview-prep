package uz.javaprep.ai;

public interface AiProvider {

    String name();

    boolean isConfigured();

    AiResponse complete(AiRequest request);
}
