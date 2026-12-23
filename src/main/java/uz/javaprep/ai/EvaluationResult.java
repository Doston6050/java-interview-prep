package uz.javaprep.ai;

import java.util.List;

public record EvaluationResult(int score, String verdict, List<String> correct, List<String> missing, List<String> wrong,
                               String fullAnswer, String code, String followUp, String provider, String model) {
}
