package uz.javaprep.ai;

import java.io.IOException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import uz.javaprep.dto.ContentBlock;

import java.util.List;
import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class TopicExplainer {

    private static final String SYSTEM_PROMPT = """
            Sen Java backend bo'yicha tajribali o'qituvchisan. Vazifang: berilgan lesson mavzusini intervyu savollariga \
            tayyorlanayotgan talaba uchun noldan, sodda va aniq tushuntirib berish.
            Til: o'zbek tili (lotin yozuvi), texnik atamalar inglizcha qoladi.

            Tushuntirishni bloklar ketma-ketligi sifatida yoz. Har bir joyda eng mos blok turini tanla:
            - TEXT: oddiy tushuntirish yetarli bo'lgan joylar. Qisqa paragraflar, ro'yxatlar uchun "- " ishlatsa bo'ladi.
            - CODE: kod misoli tushunishga yordam beradigan joylar. Qisqa, ishlaydigan Java kodi, kod ichida izoh yozma.
            - ANIMATION: jarayon yoki tuzilmani ko'z bilan ko'rish tushunishni sezilarli osonlashtiradigan joylar \
            (masalan JVM xotirasi, stack/heap, obyekt havolalari, collection ichki tuzilishi, thread'lar, request oqimi). \
            Har lessonga ko'pi bilan 2 ta animatsiya, kerak bo'lmasa umuman qo'yma.
            - ANALOGY: tushunchani kundalik hayotdan oddiy o'xshatish bilan tushuntirish (title, text).
            - MISTAKE: ko'p uchraydigan xato yoki tuzoq (title, text).
            - INTERVIEW: intervyuda shu savolga beriladigan 2-3 gaplik namunaviy javob (title, text).
            Har bir asosiy tushuncha uchun: qaysi muammoni hal qiladi, o'xshatish, kod, ko'p uchraydigan xato va intervyu javobi.

            Lesson savollarida so'ralgan barcha asosiy tushunchalarni qamra. Oxirida qisqa xulosa TEXT bloki bo'lsin.

            Faqat bitta JSON obyekt qaytar, boshqa hech narsa yozma:
            {"blocks": [
              {"type": "TEXT", "title": "ixtiyoriy sarlavha", "text": "matn"},
              {"type": "CODE", "title": "ixtiyoriy", "language": "java", "code": "kod", "caption": "kod nimani ko'rsatishi"},
              {"type": "ANIMATION", "title": "sarlavha", "caption": "umumiy izoh", "steps": [
                {"caption": "1-qadamda nima bo'layotgani", "items": [
                  {"id": "stack", "kind": "box", "label": "Stack", "x": 5, "y": 5, "w": 30, "h": 50, "color": "primary"},
                  {"id": "obj", "kind": "circle", "label": "new User()", "x": 60, "y": 20, "w": 18, "h": 12, "color": "accent"},
                  {"id": "ref", "kind": "arrow", "from": "stack", "to": "obj", "label": "reference"}
                ]}
              ]}
            ]}
            Animatsiya qoidalari: maydon kengligi 100, balandligi 60 birlik. kind: box, circle, arrow, label. \
            color: primary, accent, muted, success, danger, warning. Har bir step o'sha paytda ekranda turadigan barcha \
            elementlarni to'liq sanaydi; bir xil id keyingi stepda boshqa joyda bo'lsa, u silliq ko'chadi. \
            arrow from/to shu stepdagi elementlar id'siga ishora qiladi. 2 dan 8 gacha step bo'lsin.
            """;

    private final FallbackAiRouter router;
    private final ObjectMapper objectMapper;

    public Generated explain(String moduleTitle, String lessonTitle, List<String> questions) {
        StringBuilder q = new StringBuilder();
        int n = 0;
        for (String question : questions) {
            q.append(++n).append(". ").append(question).append('\n');
        }
        String user = PromptGuard.wrap("lesson", moduleTitle + " / " + lessonTitle, 500) + "\n\n"
                + PromptGuard.wrap("question", q.toString(), 12000) + "\n\n"
                + "Shu lesson uchun tushuntirish bloklarini JSON ko'rinishida yoz.";
        AiRequest request = new AiRequest(List.of(AiMessage.system(SYSTEM_PROMPT), AiMessage.user(user)), true, 0.4, 8192,
                AiTask.LESSON, AiSchemas.LESSON);
        for (int attempt = 1; attempt <= 2; attempt++) {
            AiResponse response = router.complete(request);
            try {
                return new Generated(parse(response.content()), response.provider());
            } catch (AiInvalidResponseException | IllegalArgumentException ex) {
                log.warn("Invalid lesson content from {} (attempt {}): {}", response.provider(), attempt, ex.getMessage());
            }
        }
        throw new AiUnavailableException("AI tushuntirishi noto'g'ri formatda keldi, qayta urinib ko'ring");
    }

    List<ContentBlock> parse(String raw) {
        JsonNode node = JsonExtractor.parseObject(objectMapper, raw);
        JsonNode blocks = node.get("blocks");
        if (blocks == null || !blocks.isArray()) {
            throw new AiInvalidResponseException("blocks array is required");
        }
        for (JsonNode block : blocks) {
            if (block instanceof ObjectNode obj && obj.path("type").isTextual()) {
                obj.put("type", obj.get("type").asText().strip().toUpperCase(Locale.ROOT));
            }
        }
        try {
            List<ContentBlock> list = objectMapper.readerFor(new TypeReference<List<ContentBlock>>() {
            }).without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(blocks);
            return ContentBlockValidator.normalize(list);
        } catch (IOException | RuntimeException e) {
            if (e instanceof IllegalArgumentException iae) {
                throw iae;
            }
            throw new AiInvalidResponseException("blocks do not match schema: " + e.getMessage());
        }
    }

    public record Generated(List<ContentBlock> blocks, String provider) {
    }
}
