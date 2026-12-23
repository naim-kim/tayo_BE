package hgu.tayo_be.guest;

import hgu.tayo_be.exception.RideFullException;
import hgu.tayo_be.ride.Ride;
import hgu.tayo_be.ride.RideRepository;
import hgu.tayo_be.user.User;
import hgu.tayo_be.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Many users try to take the last seats at once: the row lock lets exactly the free seats through. */
@SpringBootTest
@ActiveProfiles("test")
class GuestJoinConcurrencyTest {

    private static final int SEATS = 2;
    private static final int RIDERS = 6;

    @Autowired GuestService guestService;
    @Autowired GuestRepository guestRepository;
    @Autowired RideRepository rideRepository;
    @Autowired UserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        guestRepository.deleteAll();
        rideRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void concurrentJoins_neverExceedSeatCount() throws Exception {
        User host = userRepository.save(User.builder().name("Host").email("host@handong.ac.kr").build());
        Ride ride = rideRepository.save(Ride.builder()
                .host(host)
                .type(Ride.RideType.ONEWAY)
                .startDay(LocalDate.now().plusDays(1))
                .guestNumber(SEATS)
                .build());

        List<User> riders = new ArrayList<>();
        for (int i = 0; i < RIDERS; i++) {
            riders.add(userRepository.save(User.builder().name("R" + i).email("r" + i + "@handong.ac.kr").build()));
        }

        ExecutorService pool = Executors.newFixedThreadPool(RIDERS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (User rider : riders) {
            results.add(pool.submit(() -> {
                CreateGuestRequest request = new CreateGuestRequest();
                request.setUserId(rider.getUserId());
                request.setRideId(ride.getRideId());
                start.await();
                try {
                    guestService.addGuestToRide(request);
                    return true;
                } catch (RideFullException e) {
                    return false;
                }
            }));
        }
        start.countDown();

        int joined = 0;
        for (Future<Boolean> result : results) {
            if (result.get(30, TimeUnit.SECONDS)) {
                joined++;
            }
        }
        pool.shutdown();

        assertThat(joined).isEqualTo(SEATS);
        assertThat(guestRepository.countByRide(ride)).isEqualTo(SEATS);
    }
}
