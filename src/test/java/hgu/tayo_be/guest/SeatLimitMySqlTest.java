package hgu.tayo_be.guest;

import hgu.tayo_be.exception.AlreadyExistsException;
import hgu.tayo_be.exception.RideFullException;
import hgu.tayo_be.ride.Ride;
import hgu.tayo_be.ride.RideRepository;
import hgu.tayo_be.ride.RideService;
import hgu.tayo_be.ride.UpdateRideRequest;
import hgu.tayo_be.user.User;
import hgu.tayo_be.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Seat rule on real MySQL, where a REPEATABLE READ transaction keeps the snapshot of its first plain read.
 * Each test keeps one transaction open until the competing calls are waiting for it, so the overlap is
 * certain rather than a matter of timing.
 */
@Tag("mysql")
@SpringBootTest
@ActiveProfiles("mysql-test")
class SeatLimitMySqlTest {

    @Autowired GuestService guestService;
    @Autowired RideService rideService;
    @Autowired GuestRepository guestRepository;
    @Autowired RideRepository rideRepository;
    @Autowired UserRepository userRepository;
    @Autowired TransactionTemplate transaction;
    @Autowired JdbcTemplate jdbc;

    private final ExecutorService pool = Executors.newCachedThreadPool();

    @BeforeEach
    void cleanDatabase() {
        guestRepository.deleteAll();
        rideRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void stopPool() throws InterruptedException {
        pool.shutdown();
        pool.awaitTermination(30, TimeUnit.SECONDS);
    }

    @Test
    void waitingJoins_stopAtTheSeatCount() throws Exception {
        Ride ride = saveRide(2);
        List<User> riders = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            riders.add(saveUser("r" + i));
        }

        List<Future<String>> joins = new ArrayList<>();
        transaction.executeWithoutResult(tx -> {
            rideRepository.findByIdForUpdate(ride.getRideId());
            riders.forEach(rider -> joins.add(pool.submit(() -> join(rider, ride))));
            awaitBlocked(joins);
        });

        assertThat(outcomes(joins)).containsExactlyInAnyOrder("ok", "ok", "full", "full", "full", "full");
        assertThat(guestRepository.countByRide(ride)).isEqualTo(2);
    }

    @Test
    void sameUserJoiningTwiceAtOnce_isAddedOnce() throws Exception {
        Ride ride = saveRide(3);
        User rider = saveUser("rider");

        List<Future<String>> second = new ArrayList<>();
        transaction.executeWithoutResult(tx -> {
            assertThat(join(rider, ride)).isEqualTo("ok");
            second.add(pool.submit(() -> join(rider, ride)));
            awaitBlocked(second);
        });

        assertThat(outcomes(second)).containsExactly("duplicate");
        assertThat(guestRepository.countByRide(ride)).isEqualTo(1);
    }

    @Test
    void shrinkWaitingForAJoin_countsTheNewGuest() throws Exception {
        Ride ride = saveRide(2);
        join(saveUser("first"), ride);
        User second = saveUser("second");

        List<Future<String>> shrink = new ArrayList<>();
        transaction.executeWithoutResult(tx -> {
            assertThat(join(second, ride)).isEqualTo("ok");
            shrink.add(pool.submit(() -> shrinkTo(1, ride)));
            awaitBlocked(shrink);
        });

        assertThat(outcomes(shrink)).containsExactly("full");
        assertSeatsAndGuests(ride, 2, 2);
    }

    @Test
    void joinWaitingForAShrink_seesTheNewSeatCount() throws Exception {
        Ride ride = saveRide(2);
        join(saveUser("first"), ride);
        User second = saveUser("second");

        List<Future<String>> join = new ArrayList<>();
        transaction.executeWithoutResult(tx -> {
            assertThat(shrinkTo(1, ride)).isEqualTo("ok");
            join.add(pool.submit(() -> join(second, ride)));
            awaitBlocked(join);
        });

        assertThat(outcomes(join)).containsExactly("full");
        assertSeatsAndGuests(ride, 1, 1);
    }

    // ---- helpers ----------------------------------------------------------

    private String join(User user, Ride ride) {
        CreateGuestRequest request = new CreateGuestRequest();
        request.setUserId(user.getUserId());
        request.setRideId(ride.getRideId());
        try {
            guestService.addGuestToRide(request);
            return "ok";
        } catch (RideFullException e) {
            return "full";
        } catch (AlreadyExistsException e) {
            return "duplicate";
        }
    }

    private String shrinkTo(int seats, Ride ride) {
        UpdateRideRequest request = new UpdateRideRequest();
        request.setGuestNumber(seats);
        try {
            rideService.updateRide(ride.getRideId(), request);
            return "ok";
        } catch (RideFullException e) {
            return "full";
        }
    }

    /** Returns once every call either waits for a row lock or has finished. */
    private void awaitBlocked(List<Future<String>> calls) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
        while (Instant.now().isBefore(deadline)) {
            long done = calls.stream().filter(Future::isDone).count();
            Long waiting = jdbc.queryForObject(
                    "select count(*) from information_schema.innodb_trx where trx_state = 'LOCK WAIT'", Long.class);
            if (done + waiting >= calls.size()) {
                return;
            }
            try {
                Thread.sleep(200); // innodb_trx stays stale if it is read again within 100 ms
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new AssertionError("calls neither finished nor waited for a lock");
    }

    private List<String> outcomes(List<Future<String>> calls) throws Exception {
        List<String> outcomes = new ArrayList<>();
        for (Future<String> call : calls) {
            outcomes.add(call.get(30, TimeUnit.SECONDS));
        }
        return outcomes;
    }

    private void assertSeatsAndGuests(Ride ride, int seats, int guests) {
        assertThat(rideRepository.findById(ride.getRideId()).orElseThrow().getGuestNumber()).isEqualTo(seats);
        assertThat(guestRepository.countByRide(ride)).isEqualTo(guests);
    }

    private User saveUser(String name) {
        return userRepository.save(User.builder().name(name).email(name + "@handong.ac.kr").build());
    }

    private Ride saveRide(int seats) {
        return rideRepository.save(Ride.builder()
                .host(saveUser("host"))
                .type(Ride.RideType.ONEWAY)
                .startDay(LocalDate.now().plusDays(1))
                .guestNumber(seats)
                .build());
    }
}
