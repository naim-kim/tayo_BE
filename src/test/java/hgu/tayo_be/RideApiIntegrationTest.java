package hgu.tayo_be;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hgu.tayo_be.guest.GuestRepository;
import hgu.tayo_be.ride.RideRepository;
import hgu.tayo_be.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full HTTP → service → JPA path against in-memory H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RideApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired GuestRepository guestRepository;
    @Autowired RideRepository rideRepository;
    @Autowired UserRepository userRepository;

    private final String tomorrow = LocalDate.now().plusDays(1).toString();

    @BeforeEach
    void cleanDatabase() {
        guestRepository.deleteAll();
        rideRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ---- rides ------------------------------------------------------------

    @Test
    void createRide_returns201_andPadsStopsToSixSlots() throws Exception {
        UUID host = createUser("host@handong.ac.kr");

        mvc.perform(post("/api/rides").contentType(MediaType.APPLICATION_JSON).content("""
                        {"hostId":"%s","type":"ONEWAY","startDay":"%s","departureTime":"08:30",
                         "stops":["Handong","Pohang Stn"],"price":3000,"guestNumber":3}
                        """.formatted(host, tomorrow)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rideId").isNumber())
                .andExpect(jsonPath("$.host.userId").value(host.toString()))
                .andExpect(jsonPath("$.departureTime").value("08:30"))
                .andExpect(jsonPath("$.stops", hasSize(6)))
                .andExpect(jsonPath("$.stops[1]").value("Pohang Stn"))
                .andExpect(jsonPath("$.guestNumber").value(3))
                .andExpect(jsonPath("$.guests", hasSize(0)));
    }

    @Test
    void createRide_withInvalidBody_returns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/rides").contentType(MediaType.APPLICATION_JSON).content("""
                        {"type":"ONEWAY","startDay":"%s","departureTime":"25:00","guestNumber":0,"price":-1}
                        """.formatted(tomorrow)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.hostId").exists())
                .andExpect(jsonPath("$.errors.departureTime").value("must be HH:mm"))
                .andExpect(jsonPath("$.errors.guestNumber").exists())
                .andExpect(jsonPath("$.errors.price").exists());
    }

    @Test
    void createRide_withUnknownHost_returns404() throws Exception {
        mvc.perform(post("/api/rides").contentType(MediaType.APPLICATION_JSON).content("""
                        {"hostId":"%s","type":"TAXI","startDay":"%s","guestNumber":2}
                        """.formatted(UUID.randomUUID(), tomorrow)))
                .andExpect(status().isNotFound());
    }

    @Test
    void reducingSeatsBelowJoinedGuests_returns409() throws Exception {
        UUID host = createUser("host@handong.ac.kr");
        long ride = createRide(host, 3);
        join(createUser("a@handong.ac.kr"), ride).andExpect(status().isCreated());
        join(createUser("b@handong.ac.kr"), ride).andExpect(status().isCreated());

        mvc.perform(patch("/api/rides/{id}", ride).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"guestNumber\":1}"))
                .andExpect(status().isConflict());

        mvc.perform(patch("/api/rides/{id}", ride).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"guestNumber\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.guestNumber").value(2));
    }

    @Test
    void partialUpdate_keepsEndDayOfFixedRide() throws Exception {
        UUID host = createUser("host@handong.ac.kr");
        String endDay = LocalDate.now().plusMonths(3).toString();
        String res = mvc.perform(post("/api/rides").contentType(MediaType.APPLICATION_JSON).content("""
                        {"hostId":"%s","type":"FIXED","startDay":"%s","endDay":"%s","guestNumber":3}
                        """.formatted(host, tomorrow, endDay)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long ride = json.readTree(res).get("rideId").asLong();

        mvc.perform(patch("/api/rides/{id}", ride).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":2500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(2500))
                .andExpect(jsonPath("$.endDay").value(endDay));
    }

    // ---- joining ----------------------------------------------------------

    @Test
    void joinRide_returns201_withPendingPayment() throws Exception {
        long ride = createRide(createUser("host@handong.ac.kr"), 2);
        UUID guest = createUser("guest@handong.ac.kr");

        join(guest, ride)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(guest.toString()))
                .andExpect(jsonPath("$.rideId").value(ride))
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"));

        mvc.perform(get("/api/guests/ride/{id}", ride))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void joinFullRide_returns409() throws Exception {
        long ride = createRide(createUser("host@handong.ac.kr"), 1);
        join(createUser("first@handong.ac.kr"), ride).andExpect(status().isCreated());

        join(createUser("second@handong.ac.kr"), ride)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("full")));

        mvc.perform(get("/api/guests/ride/{id}", ride)).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void joiningTheSameRideTwice_returns409() throws Exception {
        long ride = createRide(createUser("host@handong.ac.kr"), 3);
        UUID guest = createUser("guest@handong.ac.kr");
        join(guest, ride).andExpect(status().isCreated());

        join(guest, ride).andExpect(status().isConflict());
    }

    @Test
    void joinUnknownRide_returns404_andMissingFields_return400() throws Exception {
        join(createUser("guest@handong.ac.kr"), 9999L).andExpect(status().isNotFound());

        mvc.perform(post("/api/guests").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.userId").exists())
                .andExpect(jsonPath("$.errors.rideId").exists());
    }

    // ---- payment status ---------------------------------------------------

    @Test
    void updatePaymentStatus_returns200_andIsStored() throws Exception {
        long ride = createRide(createUser("host@handong.ac.kr"), 2);
        String guestId = body(join(createUser("guest@handong.ac.kr"), ride)).get("guestId").asText();

        mvc.perform(patch("/api/guests/{id}/payment-status", guestId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentStatus\":\"PAYMENT_SENT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAYMENT_SENT"));

        mvc.perform(patch("/api/guests/{id}/payment-status", guestId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/guests/{id}", guestId))
                .andExpect(jsonPath("$.paymentStatus").value("CONFIRMED"));
    }

    @Test
    void updatePaymentStatus_rejectsMissingStatus_andUnknownGuest() throws Exception {
        long ride = createRide(createUser("host@handong.ac.kr"), 2);
        String guestId = body(join(createUser("guest@handong.ac.kr"), ride)).get("guestId").asText();

        mvc.perform(patch("/api/guests/{id}/payment-status", guestId).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/api/guests/{id}/payment-status", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isNotFound());
    }

    // ---- users ------------------------------------------------------------

    @Test
    void duplicateEmail_returns409_andKeepsTheMessage() throws Exception {
        createUser("same@handong.ac.kr");

        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Kim","email":"same@handong.ac.kr"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("already exists")));
    }

    @Test
    void unknownUser_returns404() throws Exception {
        mvc.perform(get("/api/users/{id}", UUID.randomUUID())).andExpect(status().isNotFound());
    }

    // ---- helpers ----------------------------------------------------------

    private UUID createUser(String email) throws Exception {
        String res = mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Tester","email":"%s","bankAccount":"KB 000-00","carNum":"12가3456"}
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(res).get("userId").asText());
    }

    private long createRide(UUID host, int seats) throws Exception {
        String res = mvc.perform(post("/api/rides").contentType(MediaType.APPLICATION_JSON).content("""
                        {"hostId":"%s","type":"ONEWAY","startDay":"%s","guestNumber":%d}
                        """.formatted(host, tomorrow, seats)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("rideId").asLong();
    }

    private ResultActions join(UUID user, long ride) throws Exception {
        return mvc.perform(post("/api/guests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":\"%s\",\"rideId\":%d}".formatted(user, ride)));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
