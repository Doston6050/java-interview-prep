package uz.javaprep.tts;

import org.junit.jupiter.api.Test;
import uz.javaprep.tts.Pronouncer.Segment;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PronouncerTest {

    @Test
    void splitsUzbekAndEnglishRuns() {
        List<Segment> segments = Pronouncer.segments("Har bir object o'z state'iga ega. Spring Boot juda qulay.");

        assertThat(segments).extracting(Segment::lang).containsExactly("uz", "en", "uz", "en", "uz", "en", "uz");
        assertThat(segments).extracting(Segment::text)
                .containsExactly("Har bir", "object", "o'z", "state", "iga ega.", "Spring Boot", "juda qulay.");
        assertThat(segments.get(4).joined()).isTrue();
        assertThat(segments.get(2).joined()).isFalse();
    }

    @Test
    void uzbekWordsWithApostrophesStayUzbek() {
        List<Segment> segments = Pronouncer.segments("To'g'ri, ma'lumot ko'p bo'lsa do'kon yo'q.");

        assertThat(segments).hasSize(1);
        assertThat(segments.get(0).lang()).isEqualTo("uz");
    }

    @Test
    void expandsIdentifiersAndAcronyms() {
        assertThat(Pronouncer.english("toString()")).isEqualTo("to String");
        assertThat(Pronouncer.english("HashMap")).isEqualTo("Hash Map");
        assertThat(Pronouncer.english("getName")).isEqualTo("get Name");
        assertThat(Pronouncer.english("System.out.println")).isEqualTo("System out println");
        assertThat(Pronouncer.english("MAX_VALUE")).isEqualTo("M A X V A L U E");
        assertThat(Pronouncer.english("JVM")).isEqualTo("J V M");
        assertThat(Pronouncer.english("JSON")).isEqualTo("JSON");
    }

    @Test
    void detectsEnglishTokens() {
        assertThat(Pronouncer.isEnglish("abstraction", false)).isTrue();
        assertThat(Pronouncer.isEnglish("getName()", false)).isTrue();
        assertThat(Pronouncer.isEnglish("OrderService", false)).isTrue();
        assertThat(Pronouncer.isEnglish("JDBC", false)).isTrue();
        assertThat(Pronouncer.isEnglish("objects", false)).isTrue();
        assertThat(Pronouncer.isEnglish("framework", false)).isTrue();
        assertThat(Pronouncer.isEnglish("kitob", false)).isFalse();
        assertThat(Pronouncer.isEnglish("bilan", false)).isFalse();
        assertThat(Pronouncer.isEnglish("ishonch", false)).isFalse();
        assertThat(Pronouncer.isEnglish("21", true)).isFalse();
        assertThat(Pronouncer.isEnglish("red", true)).isTrue();
    }

    @Test
    void inlineCodeIsEnglishAndSymbolsAreSpokenInUzbek() {
        List<Segment> segments = Pronouncer.segments("Object'larni `==` bilan emas, `equals()` bilan solishtiring.");

        assertThat(segments).extracting(Segment::lang).containsExactly("en", "uz", "en", "uz");
        assertThat(segments.get(0).text()).isEqualTo("Object");
        assertThat(segments.get(1).text()).isEqualTo("larni qo'sh teng bilan emas,");
        assertThat(segments.get(2).text()).isEqualTo("equals");
        assertThat(segments.get(3).text()).isEqualTo("bilan solishtiring.");
    }

    @Test
    void respellsForUzbekVoice() {
        assertThat(Pronouncer.uzbekText("Object'lar va abstraction haqida")).isEqualTo("objektlar va ebstrekshn haqida");
        assertThat(Pronouncer.uzbekText("JVM `toString()` ni chaqiradi")).isEqualTo("jey-vi-em tustring ni chaqiradi");
        assertThat(Pronouncer.uzbekText("HashMap va ConcurrentLinkedQueue")).isEqualTo("heshmep va konkarent linkd kyu");
        assertThat(Pronouncer.uzbekText("`balance`ni o'zgartirib bo'lmaydi")).isEqualTo("belensni o'zgartirib bo'lmaydi");
        assertThat(Pronouncer.uzbekText("Object-Oriented Programming va bir-biri")).isEqualTo("objekt orientid prougreming va bir-biri");
        assertThat(Pronouncer.respell("JSON")).isEqualTo("jeyson");
        assertThat(Pronouncer.uzbekText("`k` kalit")).isEqualTo("key kalit");
        assertThat(Pronouncer.rules("connection")).isEqualTo("konnekshn");
    }

    @Test
    void codeBlocksAndMarkdownAreSkipped() {
        String text = Pronouncer.uzbekText("## Misol\n**Class** shablon.\n```java\nint a = 1;\n```\n- birinchi");

        assertThat(text).doesNotContain("int a", "#", "*").contains("klass shablon.").contains("birinchi");
    }

    @Test
    void respellsKeywordsAndPluralsNaturally() {
        assertThat(Pronouncer.respell("finally")).isEqualTo("faynali");
        assertThat(Pronouncer.respell("finalize")).isEqualTo("faynalayz");
        assertThat(Pronouncer.respell("finalize()")).isEqualTo("faynalayz");
        assertThat(Pronouncer.respell("application")).isEqualTo("eplikeyshn");
        assertThat(Pronouncer.respell("applications")).isEqualTo("eplikeyshnz");
        assertThat(Pronouncer.respell("ApplicationContext")).isEqualTo("eplikeyshn kontekst");
        assertThat(Pronouncer.respell("SpringBootApplication")).isEqualTo("spring but eplikeyshn");
        assertThat(Pronouncer.respell("listeners")).isEqualTo("lisnerz");
        assertThat(Pronouncer.uzbekText("final, finally va finalize farqi")).isEqualTo("faynal, faynali va faynalayz farqi");
    }
}
