package uz.javaprep.ai;

public record AiMessage(AiRole role, String content) {

    public static AiMessage system(String content) {
        return new AiMessage(AiRole.SYSTEM, content);
    }

    public static AiMessage user(String content) {
        return new AiMessage(AiRole.USER, content);
    }

    public static AiMessage assistant(String content) {
        return new AiMessage(AiRole.ASSISTANT, content);
    }
}
