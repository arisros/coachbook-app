package com.coachbook.backend;

import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.backend.auth.Roles;
import com.coachbook.backend.auth.TestTokens;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Real MySQL 8.4: Flyway migrations, the dev seed and Hibernate schema validation all run here. mockpay
// is not running, so new bookings get a payment without a checkout page, as when the gateway is down.
@SpringBootTest(
        properties = {"coachbook.jwt.secret=" + TestTokens.SECRET, "coachbook.auth.admin-emails=Boss@Example.com"})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Testcontainers
class ApiIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Autowired
    private MockMvc mvc;

    private static MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.ADMIN));
    }

    @Test
    void testSeedIsLoaded() throws Exception {
        mvc.perform(asAdmin(get("/sport/getAll")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sport.length()").value(4))
                .andExpect(jsonPath("$.sport[0].themeColor").value("#19C3CF"));
        mvc.perform(asAdmin(get("/venue/getById/4")))
                .andExpect(jsonPath("$.venue[0].courtCount").value(3))
                .andExpect(jsonPath("$.venue[0].openTime").value("06:00"));
        mvc.perform(asAdmin(get("/coach/1/availability")))
                .andExpect(jsonPath("$.availability.length()").value(7))
                .andExpect(jsonPath("$.availability[0].startTime").value("06:00"))
                .andExpect(jsonPath("$.availability[0].endTime").value("11:00"));
    }

    @Test
    void testCustomerGetsNextNumber() throws Exception {
        mvc.perform(asAdmin(post("/customer/add"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"Bima Sakti\",\"email\":\"bima@example.com\"}"))
                .andExpect(status().isOk());
        mvc.perform(asAdmin(get("/customer/getAll")))
                .andExpect(jsonPath("$.customer[5].customerNumber").value("CUS-0006"))
                .andExpect(jsonPath("$.customer[5].email").value("bima@example.com"));
    }

    @Test
    void testVenueWithoutCoordinateAndDuplicateCoachEmail() throws Exception {
        mvc.perform(
                        asAdmin(post("/venue/add"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"venueName\":\"Lapangan Baru\",\"address\":\"Jl. Baru\",\"city\":\"Depok\",\"phoneNumber\":\"0217000000\"}"))
                .andExpect(status().isOk());
        mvc.perform(
                        asAdmin(post("/coach/add"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"coachName\":\"Coach Lain\",\"phoneNumber\":\"081200000000\",\"email\":\"MADE.SURF@example.com\",\"experienceYears\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage")
                        .value("Coach with email made.surf@example.com already exists"));
    }

    @Test
    void testDeletingCoachRemovesItsAvailability() throws Exception {
        mvc.perform(
                        asAdmin(post("/coach/add"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"coachName\":\"Coach Sementara\",\"phoneNumber\":\"081299999999\",\"email\":\"temp@example.com\",\"experienceYears\":2}"))
                .andExpect(status().isOk());
        mvc.perform(asAdmin(put("/coach/8/availability"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"dayOfWeek\":2,\"startTime\":\"08:00\",\"endTime\":\"10:00\"}]"))
                .andExpect(status().isOk());
        mvc.perform(asAdmin(delete("/coach/deleteById/8"))).andExpect(status().isOk());
        mvc.perform(asAdmin(get("/coach/8/availability")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage").value("Coach with id 8 not found"));
    }

    @Test
    void testHealthNeedsNoKeyButApiDoes() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/coach/getAll")).andExpect(status().isUnauthorized());
    }

    @Test
    void testPackageCatalogWithRelations() throws Exception {
        mvc.perform(get("/package/getAll?sportId=1").header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.PUBLIC)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainingPackage.length()").value(3));
        mvc.perform(asAdmin(get("/package/getAll?sportId=4&activeOnly=true")))
                .andExpect(jsonPath("$.trainingPackage.length()").value(2));
        mvc.perform(asAdmin(get("/package/getById/1")))
                .andExpect(jsonPath("$.trainingPackage[0].packageNumber").value("PKT-20261201-0001"))
                .andExpect(jsonPath("$.trainingPackage[0].coach.coachName").value("Coach Made"))
                .andExpect(jsonPath("$.trainingPackage[0].sport.themeColor").value("#19C3CF"))
                .andExpect(jsonPath("$.trainingPackage[0].venue.venueName").value("Pantai Batu Bolong"))
                .andExpect(jsonPath("$.trainingPackage[0].price").value(350000));
    }

    @Test
    void testAddPackageFromIdsOnly() throws Exception {
        mvc.perform(asAdmin(post("/package/add"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"coach":{"coachId":3},"sport":{"sportId":2},"venue":{"venueId":3},
                                 "packageName":"Skate anak","durationMinutes":45,"price":120000,"maxParticipants":2}
                                """))
                .andExpect(status().isOk());
        mvc.perform(asAdmin(get("/package/getById/11")))
                .andExpect(jsonPath("$.trainingPackage[0].packageNumber", matchesPattern("PKT-\\d{8}-0011")))
                .andExpect(jsonPath("$.trainingPackage[0].coach.coachName").value("Coach Dimas"))
                .andExpect(jsonPath("$.trainingPackage[0].active").value(true));
    }

    @Test
    void testCustomerBooksAndOnlyTheRightPeopleSeeIt() throws Exception {
        LocalDate day = workday(7);
        String raka = TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", 1));

        mvc.perform(post("/booking/add")
                        .header(HttpHeaders.AUTHORIZATION, raka)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, day, "07:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.booking[0].bookingNumber", matchesPattern("BKG-\\d{8}-\\d{4}")))
                .andExpect(jsonPath("$.booking[0].status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.booking[0].endTime").value("08:30"))
                .andExpect(jsonPath("$.booking[0].totalPrice").value(350000))
                .andExpect(jsonPath("$.booking[0].coach.coachName").value("Coach Made"));

        mvc.perform(get("/booking/slots?packageId=1&date=" + day)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.PUBLIC)))
                .andExpect(
                        jsonPath("$.slot[?(@.startTime == '07:00')].available").value(false))
                .andExpect(
                        jsonPath("$.slot[?(@.startTime == '08:30')].available").value(true));

        mvc.perform(get("/booking/getAll")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.COACH, Map.of("coachId", 1))))
                .andExpect(
                        jsonPath("$.booking[?(@.bookingDate == '" + day + "')]").isNotEmpty());
        mvc.perform(get("/booking/getAll")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.COACH, Map.of("coachId", 4))))
                .andExpect(
                        jsonPath("$.booking[?(@.bookingDate == '" + day + "')]").isEmpty());
        mvc.perform(get("/booking/getAll")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", 2))))
                .andExpect(
                        jsonPath("$.booking[?(@.bookingDate == '" + day + "')]").isEmpty());
    }

    @Test
    void testCustomersRacingForTheSameSlotGetExactlyOneBooking() throws Exception {
        LocalDate day = workday(8);
        int racers = 8;
        List<Callable<String>> calls = new ArrayList<>();
        for (int i = 0; i < racers; i++) {
            long customerId = 1 + i % 5;
            calls.add(() -> {
                var response = mvc.perform(post("/booking/add")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", customerId)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(bookingJson(1, day, "09:00")))
                        .andReturn()
                        .getResponse();
                return response.getStatus() + " " + response.getContentAsString();
            });
        }

        List<String> results = race(calls);

        // The losers must be turned away by the clash check, not by some other error such as a duplicate number.
        assertEquals(1, results.stream().filter(r -> r.startsWith("200")).count(), "results " + results);
        assertEquals(
                racers - 1,
                results.stream()
                        .filter(r -> r.startsWith("400") && r.contains("Coach Made already has a booking"))
                        .count(),
                "results " + results);
    }

    @Test
    void testLoginCreatesTheCustomerOnceAndCoachModeNeedsACoachRecord() throws Exception {
        String system = TestTokens.bearer(Roles.SYSTEM);
        String google = "{\"email\":\"Login.Test@Example.com\",\"name\":\"Login Test\",\"mode\":\"customer\"}";

        String first = mvc.perform(post("/auth/resolve")
                        .header(HttpHeaders.AUTHORIZATION, system)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(google))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identity.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.identity.email").value("login.test@example.com"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        mvc.perform(post("/auth/resolve")
                        .header(HttpHeaders.AUTHORIZATION, system)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(google))
                .andExpect(status().isOk())
                .andExpect(content().json(first));

        mvc.perform(post("/auth/resolve")
                        .header(HttpHeaders.AUTHORIZATION, system)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"made.surf@example.com\",\"name\":\"Made\",\"mode\":\"coach\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identity.role").value("COACH"))
                .andExpect(jsonPath("$.identity.coachId").value(1));
        mvc.perform(post("/auth/resolve")
                        .header(HttpHeaders.AUTHORIZATION, system)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"login.test@example.com\",\"name\":\"Login Test\",\"mode\":\"coach\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage")
                        .value("Email login.test@example.com is not registered as a coach; "
                                + "ask an admin to add it to the coach data"));
    }

    @Test
    void testAdminEmailListComesFromConfiguration() throws Exception {
        mvc.perform(post("/auth/resolve")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.SYSTEM))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"boss@example.com\",\"name\":\"Boss\",\"mode\":\"coach\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identity.role").value("ADMIN"));
    }

    @Test
    void testPackageWithBookingsCannotBeDeleted() throws Exception {
        mvc.perform(post("/booking/add")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", 2)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(4, next(DayOfWeek.WEDNESDAY, 9), "15:00")))
                .andExpect(status().isOk());

        mvc.perform(asAdmin(delete("/package/deleteById/4")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage")
                        .value("Package Skateboard dasar is still used by 1 booking; deactivate it instead"));
    }

    // The next Monday to Saturday at least this many days ahead, so the coach seed hours apply.
    private static LocalDate workday(int daysAhead) {
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Jakarta")).plusDays(daysAhead);
        while (day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
        }
        return day;
    }

    // For a coach who does not work every weekday, such as Coach Dimas (Wednesday to Sunday).
    private static LocalDate next(DayOfWeek weekday, int daysAhead) {
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Jakarta")).plusDays(daysAhead);
        while (day.getDayOfWeek() != weekday) {
            day = day.plusDays(1);
        }
        return day;
    }

    private static String bookingJson(long packageId, LocalDate day, String start) {
        return "{\"trainingPackage\":{\"packageId\":" + packageId + "},\"bookingDate\":\"" + day + "\",\"startTime\":\""
                + start + "\",\"participants\":1}";
    }

    // Releases all calls at the same moment and returns what each one got back.
    private static List<String> race(List<Callable<String>> calls) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(calls.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (Callable<String> call : calls) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.call();
                }));
            }
            start.countDown();
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void testMasterUsedByPackageCannotBeDeleted() throws Exception {
        mvc.perform(asAdmin(delete("/coach/deleteById/1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage")
                        .value("Coach Made is still used by 2 packages; deactivate the coach instead"));
        mvc.perform(asAdmin(delete("/venue/deleteById/2")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage").value("Venue Pantai Kuta is still used by 1 package"));
    }
}
