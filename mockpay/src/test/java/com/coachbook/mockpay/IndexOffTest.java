package com.coachbook.mockpay;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "mockpay.server-key=test-server-key-16+",
            "mockpay.webhook-secret=test-webhook-secret-at-least-32-bytes",
            "mockpay.index-enabled=false"
        })
@AutoConfigureMockMvc
class IndexOffTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void testHomePageDoesNotListChargesWhenSwitchedOff() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(containsString("dimatikan")));
    }
}
