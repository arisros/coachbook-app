package com.coachbook.mockpay;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "mockpay.server-key=test-server-key-16+",
            "mockpay.webhook-secret=test-webhook-secret-at-least-32-bytes",
            "mockpay.public-url=http://pay.test"
        })
@AutoConfigureMockMvc
class MockpayApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void testServerKeyIsRequired() throws Exception {
        mvc.perform(post("/charges").contentType(MediaType.APPLICATION_JSON).content(chargeJson()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/charges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-key-wrong-key")
                        .header("Idempotency-Key", "PAY-X")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(chargeJson()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testCreateReadAndOpenTheCheckoutPage() throws Exception {
        String body = mvc.perform(post("/charges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-server-key-16+")
                        .header("Idempotency-Key", "PAY-API-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(chargeJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.checkoutUrl", startsWith("http://pay.test/checkout/mp_")))
                .andExpect(jsonPath("$.callbackUrl").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String ref = body.replaceAll(".*\"providerRef\":\"(mp_[a-z0-9]+)\".*", "$1");

        mvc.perform(get("/charges/" + ref).header(HttpHeaders.AUTHORIZATION, "Bearer test-server-key-16+"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference").value("PAY-API-1"));
        mvc.perform(get("/checkout/" + ref))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Rp350.000")));
    }

    @Test
    void testChargeListIsOnByDefault() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(startsWith("<!DOCTYPE html>")));
    }

    @Test
    void testBadChargeIs400() throws Exception {
        mvc.perform(post("/charges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-server-key-16+")
                        .header("Idempotency-Key", "PAY-API-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"PAY-API-2\",\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Field amount must be more than 0"));
    }

    private static String chargeJson() {
        LocalDateTime expiresAt = LocalDateTime.now(ZoneId.of("Asia/Jakarta")).plusMinutes(15);
        return "{\"reference\":\"PAY-API-1\",\"amount\":350000,\"callbackUrl\":\"http://backend/payment/webhook\","
                + "\"expiresAt\":\"" + expiresAt.withNano(0) + "\"}";
    }
}
