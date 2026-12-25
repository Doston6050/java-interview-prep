package uz.javaprep.service;

import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.ContentBlock.BlockType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class AnswerExtractor {

    public record Match(String text, int blockIndex, double score) {
    }

    private static final double THRESHOLD = 0.55;
    private static final double INDEX_THRESHOLD = 0.2;
    private static final Set<String> SUFFIXES = Set.of("s", "es", "i", "si", "ni", "ning", "ga", "da", "dan", "dagi", "lar", "lari",
            "larni", "larning", "larga", "larda", "lardan", "ini", "ining", "iga", "ida", "idan", "idagi", "ed", "ing", "d", "imiz", "miz", "ingiz", "ladi", "adi", "sa", "ish", "ishimiz", "ilgan", "gan", "lgan", "mi");
    private static final int MAX_CHARS = 900;
    private static final Set<String> STOP = Set.of("nima", "nimaga", "nimasi", "nimaning", "qanday", "qandey", "qaysi", "qachon",
            "nechta", "necha", "nechi", "xil", "va", "yoki", "bilan", "uchun", "kerak", "bu", "bor", "mi", "mumkin", "the", "of", "a",
            "an", "in", "da", "dagi", "ning", "ni", "lar", "larni", "farqi", "farq", "ayting", "aytib", "bering", "keltiring",
            "misol", "tushuntiring", "hamma", "barcha", "yani", "ya'ni", "kerakmi", "bo'ladi", "boladi", "qiladi", "ishlatiladi", "o'rtasidagi", "ortasidagi", "orasida", "java", "javada");

    private AnswerExtractor() {
    }

    public static Match find(List<ContentBlock> blocks, String question, int questionIndex, int questionCount) {
        if (blocks == null || blocks.isEmpty()) {
            return null;
        }
        Set<String> q = tokens(question);
        List<Integer> interviews = new ArrayList<>();
        List<Integer> candidates = new ArrayList<>();
        List<Set<String>> titles = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            ContentBlock b = blocks.get(i);
            if (b.type() == BlockType.INTERVIEW) {
                interviews.add(i);
            } else if (b.type() != BlockType.TEXT || b.title() == null) {
                continue;
            }
            candidates.add(i);
            titles.add(tokens(b.title()));
        }
        int bestIndex = -1;
        double best = 0;
        for (int c = 0; c < candidates.size(); c++) {
            int i = candidates.get(c);
            double s = similarity(q, titles.get(c), titles) + (blocks.get(i).type() == BlockType.INTERVIEW ? 0.05 : 0);
            if (s > best) {
                best = s;
                bestIndex = i;
            }
        }
        if (!interviews.isEmpty() && interviews.size() == questionCount && questionIndex >= 0 && questionIndex < questionCount) {
            int i = interviews.get(questionIndex);
            double s = similarity(q, tokens(blocks.get(i).title()), titles) + 0.05;
            if (s >= INDEX_THRESHOLD && s + 0.15 >= best) {
                return new Match(shorten(blocks.get(i).text()), i, s);
            }
        }
        if (bestIndex >= 0 && best >= THRESHOLD) {
            return new Match(shorten(blocks.get(bestIndex).text()), bestIndex, best);
        }
        return null;
    }

    static Set<String> tokens(String text) {
        Set<String> result = new HashSet<>();
        if (text == null) {
            return result;
        }
        String normalized = text.toLowerCase(Locale.ROOT)
                .replaceAll("[ʻʼ’‘`]", "'")
                .replace("kontrakt", "contract")
                .replace("ierarxiya", "hierarchy")
                .replaceAll("[^a-z0-9'@ ]+", " ");
        for (String raw : normalized.split("\\s+")) {
            String t = raw.replaceAll("^'+|'+$", "");
            int apostrophe = t.indexOf('\'');
            if (apostrophe > 2 && !t.matches("^[a-z]'[a-z].*")) {
                t = t.substring(0, apostrophe);
            }
            if (t.length() < 2 || STOP.contains(t)) {
                continue;
            }
            result.add(t);
        }
        return result;
    }

    static double similarity(Set<String> question, Set<String> title, List<Set<String>> all) {
        if (question.isEmpty() || title.isEmpty()) {
            return 0;
        }
        double questionWeight = 0;
        double questionHit = 0;
        for (String a : question) {
            double w = weight(a, all);
            questionWeight += w;
            if (contains(title, a)) {
                questionHit += w;
            }
        }
        double titleWeight = 0;
        double titleHit = 0;
        for (String b : title) {
            double w = weight(b, all);
            titleWeight += w;
            if (contains(question, b)) {
                titleHit += w;
            }
        }
        return 0.75 * questionHit / questionWeight + 0.25 * titleHit / titleWeight;
    }

    private static double weight(String token, List<Set<String>> all) {
        int df = 0;
        for (Set<String> t : all) {
            if (contains(t, token)) {
                df++;
            }
        }
        return Math.log(1.0 + (double) (all.size() + 1) / (df + 1));
    }

    private static boolean contains(Set<String> words, String token) {
        for (String w : words) {
            if (same(w, token)) {
                return true;
            }
        }
        return false;
    }

    private static boolean same(String a, String b) {
        if (a.equals(b)) {
            return true;
        }
        int max = Math.min(a.length(), b.length());
        int common = 0;
        while (common < max && a.charAt(common) == b.charAt(common)) {
            common++;
        }
        for (int p = common; p >= 3; p--) {
            if (suffix(a.substring(p)) && suffix(b.substring(p))) {
                return true;
            }
        }
        return false;
    }

    private static boolean suffix(String rest) {
        return rest.isEmpty() || SUFFIXES.contains(rest);
    }

    static String shorten(String text) {
        if (text == null) {
            return "";
        }
        String t = text.strip();
        if (t.length() <= MAX_CHARS) {
            return t;
        }
        int cut = -1;
        for (int i = MAX_CHARS; i >= MAX_CHARS / 2; i--) {
            char c = t.charAt(i);
            if ((c == '.' || c == '!' || c == '?') && (i + 1 >= t.length() || Character.isWhitespace(t.charAt(i + 1)))) {
                cut = i + 1;
                break;
            }
        }
        return cut > 0 ? t.substring(0, cut) : t.substring(0, MAX_CHARS).strip() + "…";
    }
}
