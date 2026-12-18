package uz.javaprep.importer;

import java.util.List;

public record ParsedModule(String code, int orderNo, String title, String sourceFile, List<ParsedLesson> lessons) {
}
