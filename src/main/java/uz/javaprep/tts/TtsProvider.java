package uz.javaprep.tts;

public interface TtsProvider {

    String name();

    boolean isConfigured();

    byte[] synthesize(String text, String voice);
}
