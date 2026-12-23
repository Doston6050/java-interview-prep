package uz.javaprep.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uz.javaprep.TestAuth;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.tts.TtsProvider;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SpeechControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @MockitoBean
    private TtsProvider ttsProvider;

    @Test
    void speaksCleanedTextWhenConfigured() throws Exception {
        when(ttsProvider.isConfigured()).thenReturn(true);
        when(ttsProvider.synthesize(anyString(), anyString())).thenReturn(new byte[]{1, 2, 3});
        String auth = TestAuth.registerUser(mvc, om);

        mvc.perform(get("/api/speech/status").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.defaultVoice").value("zamira"));

        mvc.perform(post("/api/speech").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"**JVM** bu `virtual` mashina.\",\"voice\":\"yulduz\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("audio/mpeg"))
                .andExpect(content().bytes(new byte[]{1, 2, 3}));
        verify(ttsProvider).synthesize(argThat(t -> t.equals("jey-vi-em bu virtual mashina.")), eq("yulduz"));

        mvc.perform(post("/api/speech").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"salom\",\"voice\":\"robot\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/speech/segments").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Har bir object'ning state'i bor\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lang").value("uz"))
                .andExpect(jsonPath("$[1].lang").value("en"))
                .andExpect(jsonPath("$[1].text").value("object"))
                .andExpect(jsonPath("$[1].uz").value("objekt"))
                .andExpect(jsonPath("$[2].text").value("ning"))
                .andExpect(jsonPath("$[2].joined").value(true));
    }

    @Test
    void rejectsWhenNotConfiguredOrAnonymous() throws Exception {
        when(ttsProvider.isConfigured()).thenReturn(false);
        String auth = TestAuth.registerUser(mvc, om);

        mvc.perform(post("/api/speech").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"salom\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/speech").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"salom\"}"))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(post("/api/speech").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"\"}"))
                .andExpect(status().isBadRequest());
        verify(ttsProvider, never()).synthesize(anyString(), anyString());
    }
}
