package uz.javaprep.importer;

import java.util.List;

public record ParsedLesson(String title, List<String> questions) {
}
