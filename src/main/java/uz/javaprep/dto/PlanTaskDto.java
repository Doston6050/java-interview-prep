package uz.javaprep.dto;

public record PlanTaskDto(String type, Long lessonId, Integer moduleNo, Integer lessonNo, String title, boolean done,
                          int progress, int goal) {
}
