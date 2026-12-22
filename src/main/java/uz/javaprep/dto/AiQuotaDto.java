package uz.javaprep.dto;

public record AiQuotaDto(int limit, int used, int remaining, boolean unlimited) {
}
