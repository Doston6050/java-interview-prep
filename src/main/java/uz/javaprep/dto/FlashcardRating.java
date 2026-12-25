package uz.javaprep.dto;

public enum FlashcardRating {
    AGAIN(1),
    HARD(3),
    GOOD(5);

    private final int quality;

    FlashcardRating(int quality) {
        this.quality = quality;
    }

    public int quality() {
        return quality;
    }
}
