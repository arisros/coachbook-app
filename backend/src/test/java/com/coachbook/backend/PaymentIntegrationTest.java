package com.coachbook.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.backend.auth.Roles;
import com.coachbook.backend.auth.TestTokens;
import com.coachbook.backend.notification.NotificationLogRepository;
import com.coachbook.backend.transaction.payment.MockpayClient;
import com.coachbook.backend.transaction.payment.Payment;
import com.coachbook.backend.transaction.payment.PaymentExpiryJob;
import com.coachbook.backend.transaction.payment.PaymentRepository;
import com.coachbook.backend.transaction.payment.WebhookVerifier;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// The whole payment path with a real MySQL; only mockpay itself is replaced by a stub.
@SpringBootTest(
        properties = {
            "coachbook.jwt.secret=" + TestTokens.SECRET,
            "coachbook.payment.webhook-secret=" + PaymentIntegrationTest.WEBHOOK_SECRET,
            "coachbook.payment.expiry-check=PT1H"
        })
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Testcontainers
class PaymentIntegrationTest {

    static final String WEBHOOK_SECRET = "integration-webhook-secret-32-bytes!!";

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @MockitoBean
    private MockpayClient mockpayClient;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @Autowired
    private PaymentExpiryJob expiryJob;

    @BeforeEach
    void stubMockpay() {
        when(mockpayClient.createCharge(any())).thenAnswer(call -> {
            Payment payment = call.getArgument(0);
            String ref = "mp_" + payment.getPaymentNumber().replace("-", "").toLowerCase();
            return new MockpayClient.Charge(ref, "http://mockpay.test/checkout/" + ref, "PENDING", null, null, null);
        });
    }

    @Test
    void testPaidWebhookConfirmsTheBooking() throws Exception {
        JsonNode booked = book(workday(10), "06:00");
        long bookingId = booked.at("/booking/0/bookingId").asLong();
        String ref = booked.at("/payment/0/providerRef").asText();
        assertEquals(
                "http://mockpay.test/checkout/" + ref,
                booked.at("/payment/0/checkoutUrl").asText());
        assertEquals("PENDING", booked.at("/payment/0/status").asText());

        String body = event("evt_" + UUID.randomUUID(), "payment.paid", ref, "350000");
        webhook(body, now())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("APPLIED"));

        mvc.perform(get("/booking/getById/" + bookingId).header(HttpHeaders.AUTHORIZATION, raka()))
                .andExpect(jsonPath("$.booking[0].status").value("CONFIRMED"));
        mvc.perform(get("/payment/getById/" + booked.at("/payment/0/paymentId").asLong())
                        .header(HttpHeaders.AUTHORIZATION, raka()))
                .andExpect(jsonPath("$.payment[0].status").value("PAID"));
        assertEquals(
                "booking.confirmed",
                notificationLogRepository
                        .findByBookingIdOrderByIdAsc(bookingId)
                        .get(0)
                        .getEventType());

        webhook(body, now())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("APPLIED"));
        assertEquals(
                1,
                notificationLogRepository.findByBookingIdOrderByIdAsc(bookingId).size());
    }

    @Test
    void testForgedOrOldWebhooksAreRefused() throws Exception {
        String body = event("evt_forged", "payment.paid", "mp_x", "1");

        mvc.perform(post("/payment/webhook")
                        .header("X-Timestamp", now())
                        .header("X-Signature", "0".repeat(64))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status.responseMessage").value("Invalid webhook signature"));
        webhook(body, now() - 600)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status.responseMessage").value("Webhook timestamp is too old or in the future"));
    }

    @Test
    void testWrongAmountIsRecordedButChangesNothing() throws Exception {
        JsonNode booked = book(workday(10), "07:30");
        long paymentId = booked.at("/payment/0/paymentId").asLong();

        webhook(
                        event(
                                "evt_" + UUID.randomUUID(),
                                "payment.paid",
                                booked.at("/payment/0/providerRef").asText(),
                                "1000"),
                        now())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("REJECTED"));

        mvc.perform(get("/payment/" + paymentId + "/events").header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(jsonPath("$.paymentEvent[0].outcome").value("REJECTED"))
                .andExpect(jsonPath("$.paymentEvent[0].source").value("WEBHOOK"));
        mvc.perform(get("/payment/getById/" + paymentId).header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(jsonPath("$.payment[0].status").value("PENDING"))
                .andExpect(jsonPath("$.payment[0].booking.status").value("PENDING_PAYMENT"));
    }

    @Test
    void testFailedPaymentCanBePaidAgain() throws Exception {
        JsonNode booked = book(workday(10), "09:00");
        long bookingId = booked.at("/booking/0/bookingId").asLong();

        webhook(
                        event(
                                "evt_" + UUID.randomUUID(),
                                "payment.failed",
                                booked.at("/payment/0/providerRef").asText(),
                                "350000"),
                        now())
                .andExpect(status().isOk());
        mvc.perform(get("/payment/getById/" + booked.at("/payment/0/paymentId").asLong())
                        .header(HttpHeaders.AUTHORIZATION, raka()))
                .andExpect(jsonPath("$.payment[0].status").value("FAILED"));

        mvc.perform(post("/payment/add")
                        .header(HttpHeaders.AUTHORIZATION, raka())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"booking\":{\"bookingId\":" + bookingId + "},\"method\":\"VA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment[0].status").value("PENDING"))
                .andExpect(jsonPath("$.payment[0].method").value("VA"));
    }

    @Test
    void testStatusCheckConfirmsWhenTheWebhookWasLost() throws Exception {
        JsonNode booked = book(workday(11), "06:00");
        long paymentId = booked.at("/payment/0/paymentId").asLong();
        String ref = booked.at("/payment/0/providerRef").asText();
        when(mockpayClient.getCharge(ref))
                .thenReturn(new MockpayClient.Charge(
                        ref, null, "PAID", new BigDecimal("350000"), LocalDateTime.now(), "evt_lost_" + ref));

        mvc.perform(post("/payment/checkStatus/" + paymentId).header(HttpHeaders.AUTHORIZATION, raka()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment[0].status").value("PAID"))
                .andExpect(jsonPath("$.payment[0].booking.status").value("CONFIRMED"));
        mvc.perform(get("/payment/" + paymentId + "/events").header(HttpHeaders.AUTHORIZATION, raka()))
                .andExpect(jsonPath("$.paymentEvent[0].source").value("RECONCILE"))
                .andExpect(jsonPath("$.paymentEvent[0].outcome").value("APPLIED"));
    }

    @Test
    void testUnpaidBookingExpiresAndFreesTheSlot() throws Exception {
        LocalDate day = workday(11);
        JsonNode booked = book(day, "07:30");
        Payment payment = paymentRepository
                .findById(booked.at("/payment/0/paymentId").asLong())
                .orElseThrow();
        payment.setExpiresAt(LocalDateTime.now(ZoneId.of("Asia/Jakarta")).minusMinutes(1));
        paymentRepository.save(payment);

        PaymentExpiryJob.Result result = expiryJob.expireOverdue();

        assertEquals(1, result.payments());
        assertEquals(1, result.bookings());
        mvc.perform(get("/booking/getById/" + booked.at("/booking/0/bookingId").asLong())
                        .header(HttpHeaders.AUTHORIZATION, raka()))
                .andExpect(jsonPath("$.booking[0].status").value("EXPIRED"));
        book(day, "07:30");
    }

    @Test
    void testIncompleteWebhookIsRefused() throws Exception {
        webhook("{\"eventId\":\"evt_incomplete\",\"type\":\"payment.paid\"}", now())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage")
                        .value("A payment result needs eventId, type and providerRef"));
        webhook("not json", now())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage").value("Webhook body is not valid JSON"));
    }

    @Test
    void testOnlyTheOwnerAndAdminSeeAPayment() throws Exception {
        JsonNode booked = book(workday(11), "09:00");
        long paymentId = booked.at("/payment/0/paymentId").asLong();

        mvc.perform(get("/payment/getById/" + paymentId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", 2))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/payment/getAll")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.COACH, Map.of("coachId", 1))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/payment/getById/" + paymentId).header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(status().isOk());
    }

    private JsonNode book(LocalDate day, String start) throws Exception {
        String json = mvc.perform(post("/booking/add")
                        .header(HttpHeaders.AUTHORIZATION, raka())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"trainingPackage\":{\"packageId\":1},\"bookingDate\":\"" + day
                                + "\",\"startTime\":\"" + start + "\",\"participants\":1}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(json);
    }

    private ResultActions webhook(String body, long timestamp) throws Exception {
        return mvc.perform(post("/payment/webhook")
                .header("X-Timestamp", timestamp)
                .header("X-Signature", WebhookVerifier.sign(WEBHOOK_SECRET, timestamp, body))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String event(String eventId, String type, String ref, String amount) {
        return "{\"eventId\":\"" + eventId + "\",\"type\":\"" + type + "\",\"providerRef\":\"" + ref + "\",\"amount\":"
                + amount + ",\"paidAt\":\"2026-12-15T10:05:00\"}";
    }

    private static long now() {
        return Instant.now().getEpochSecond();
    }

    private static String raka() {
        return TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", 1));
    }

    private static String admin() {
        return TestTokens.bearer(Roles.ADMIN);
    }

    private static LocalDate workday(int daysAhead) {
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Jakarta")).plusDays(daysAhead);
        while (day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
        }
        return day;
    }
}
