package uz.javaprep.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import uz.javaprep.TestcontainersConfiguration;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StaticFrontendTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void rootForwardsToIndex() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
    }

    @Test
    void frontendFilesArePublic() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk()).andExpect(content().string(containsString("js/app.js")));
        mvc.perform(get("/sw.js")).andExpect(status().isOk());
        mvc.perform(get("/config.js")).andExpect(status().isOk()).andExpect(content().string(containsString("apiBase")));
        mvc.perform(get("/manifest.json")).andExpect(status().isOk()).andExpect(content().string(containsString("Java Interview Prep")));
        mvc.perform(get("/js/views/learn.js")).andExpect(status().isOk());
        mvc.perform(get("/icons/icon-192.png")).andExpect(status().isOk());
    }

    @Test
    void apiStillNeedsToken() throws Exception {
        mvc.perform(get("/api/modules")).andExpect(status().isUnauthorized());
    }
}
