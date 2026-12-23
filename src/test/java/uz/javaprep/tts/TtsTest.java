package uz.javaprep.tts;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TtsTest {

    private static final String URL = "https://tts.api.cloud.yandex.net/speech/v1/tts:synthesize";

    @Test
    void cleanRemovesCodeAndMarkdown() {
        String cleaned = SpeechTextPreparer.clean("## Sarlavha\n**JVM** bu `virtual` mashina.\n```java\nint a;\n```\n- birinchi");
        assertThat(cleaned).doesNotContain("#", "*", "`", "int a");
        assertThat(cleaned).contains("JVM bu virtual mashina.").contains("birinchi");
    }

    @Test
    void chunksRespectMaxLength() {
        String text = "Birinchi gap. ".repeat(50) + "x".repeat(130);
        List<String> chunks = SpeechTextPreparer.chunks(text, 100);
        assertThat(chunks).allSatisfy(c -> assertThat(c.length()).isLessThanOrEqualTo(100));
        assertThat(String.join(" ", chunks).replace(" ", "")).isEqualTo(text.replace(" ", ""));
    }

    @Test
    void yandexSendsFormAndConcatenatesChunks() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        YandexTtsProvider provider = new YandexTtsProvider(builder.build(), new TtsProperties.Yandex("y-key", "folder1", null, null));
        String text = "Gap. ".repeat(1200);

        server.expect(ExpectedCount.times(2), requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Api-Key y-key"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("lang=uz-UZ")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("voice=zamira")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("folderId=folder1")))
                .andRespond(withSuccess(new byte[]{1, 2, 3}, MediaType.parseMediaType("audio/mpeg")));

        byte[] mp3 = provider.synthesize(text, "zamira");
        assertThat(mp3).containsExactly(1, 2, 3, 1, 2, 3);
        server.verify();
    }

    @Test
    void yandexErrorsBecomeTtsException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        YandexTtsProvider provider = new YandexTtsProvider(builder.build(), new TtsProperties.Yandex("k", null, null, null));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> provider.synthesize("Salom.", "zamira")).isInstanceOf(TtsException.class);
        assertThat(new YandexTtsProvider(builder.build(), new TtsProperties.Yandex(null, null, null, null)).isConfigured()).isFalse();
    }
}
