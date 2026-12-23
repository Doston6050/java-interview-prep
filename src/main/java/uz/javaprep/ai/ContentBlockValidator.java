package uz.javaprep.ai;

import uz.javaprep.dto.AnimationItem;
import uz.javaprep.dto.AnimationStep;
import uz.javaprep.dto.ContentBlock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ContentBlockValidator {

    public static final int MAX_BLOCKS = 80;
    public static final int MAX_ANIMATIONS = 6;
    public static final Set<String> KINDS = Set.of("box", "circle", "arrow", "label");
    public static final Set<String> COLORS = Set.of("primary", "accent", "muted", "success", "danger", "warning");

    private ContentBlockValidator() {
    }

    public static List<ContentBlock> normalize(List<ContentBlock> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            throw new IllegalArgumentException("blocks bo'sh bo'lmasligi kerak");
        }
        if (blocks.size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("blocks soni " + MAX_BLOCKS + " tadan oshmasligi kerak");
        }
        List<ContentBlock> result = new ArrayList<>();
        int animations = 0;
        for (int i = 0; i < blocks.size(); i++) {
            ContentBlock b = blocks.get(i);
            String where = "blocks[" + i + "]";
            if (b == null || b.type() == null) {
                throw new IllegalArgumentException(where + ".type majburiy (TEXT, CODE, ANIMATION, ANALOGY, MISTAKE, INTERVIEW)");
            }
            switch (b.type()) {
                case TEXT, ANALOGY, MISTAKE, INTERVIEW -> result.add(new ContentBlock(b.type(), trim(b.title(), 200), require(b.text(), where + ".text", 6000),
                        null, null, null, null));
                case CODE -> result.add(new ContentBlock(b.type(), trim(b.title(), 200), null,
                        b.language() == null || b.language().isBlank() ? "java" : trim(b.language(), 20).toLowerCase(Locale.ROOT),
                        require(b.code(), where + ".code", 6000), trim(b.caption(), 500), null));
                case ANIMATION -> {
                    animations++;
                    if (animations > MAX_ANIMATIONS) {
                        throw new IllegalArgumentException("animatsiyalar soni " + MAX_ANIMATIONS + " tadan oshmasligi kerak");
                    }
                    result.add(new ContentBlock(b.type(), require(b.title(), where + ".title", 200), null, null, null,
                            trim(b.caption(), 500), steps(b.steps(), where)));
                }
            }
        }
        if (result.stream().noneMatch(b -> b.type() == ContentBlock.BlockType.TEXT)) {
            throw new IllegalArgumentException("kamida bitta TEXT blok bo'lishi kerak");
        }
        return result;
    }

    private static List<AnimationStep> steps(List<AnimationStep> steps, String where) {
        if (steps == null || steps.isEmpty() || steps.size() > 12) {
            throw new IllegalArgumentException(where + ".steps 1 dan 12 tagacha bo'lishi kerak");
        }
        List<AnimationStep> result = new ArrayList<>();
        for (int s = 0; s < steps.size(); s++) {
            AnimationStep step = steps.get(s);
            String sw = where + ".steps[" + s + "]";
            if (step == null) {
                throw new IllegalArgumentException(sw + " bo'sh");
            }
            List<AnimationItem> items = step.items() == null ? List.of() : step.items();
            if (items.size() > 24) {
                throw new IllegalArgumentException(sw + ".items 24 tadan oshmasligi kerak");
            }
            Set<String> ids = new HashSet<>();
            List<AnimationItem> shapes = new ArrayList<>();
            for (AnimationItem item : items) {
                String kind = item == null || item.kind() == null ? "" : item.kind().toLowerCase(Locale.ROOT);
                if (!KINDS.contains(kind)) {
                    throw new IllegalArgumentException(sw + " noma'lum kind: " + kind);
                }
                String id = require(item.id(), sw + ".id", 40);
                if (!ids.add(id)) {
                    throw new IllegalArgumentException(sw + " takroriy id: " + id);
                }
            }
            for (AnimationItem item : items) {
                String kind = item.kind().toLowerCase(Locale.ROOT);
                String color = item.color() == null || !COLORS.contains(item.color().toLowerCase(Locale.ROOT)) ? "primary" : item.color().toLowerCase(Locale.ROOT);
                if (kind.equals("arrow")) {
                    if (item.from() == null || item.to() == null || !ids.contains(item.from()) || !ids.contains(item.to())) {
                        throw new IllegalArgumentException(sw + " arrow from/to shu stepdagi elementlarga ishora qilishi kerak");
                    }
                    shapes.add(new AnimationItem(item.id(), kind, trim(item.label(), 60), null, null, null, null, item.from(), item.to(), color));
                } else {
                    shapes.add(new AnimationItem(item.id(), kind, trim(item.label(), 80),
                            clamp(item.x(), 0, 100, 10), clamp(item.y(), 0, 60, 10),
                            clamp(item.w(), 2, 100, kind.equals("label") ? 30 : 20), clamp(item.h(), 2, 60, kind.equals("label") ? 6 : 12),
                            null, null, color));
                }
            }
            result.add(new AnimationStep(require(step.caption(), sw + ".caption", 400), shapes));
        }
        return result;
    }

    private static String require(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " majburiy");
        }
        String v = value.strip();
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static String trim(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.strip();
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static Double clamp(Double value, double min, double max, double fallback) {
        if (value == null || value.isNaN()) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }
}
