package hgu.tayo_be.ride;

import hgu.tayo_be.user.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RideRepository extends JpaRepository<Ride, Long> {
    List<Ride> findByHost(User host);
    List<Ride> findByStartDayGreaterThanEqual(LocalDate date);
    List<Ride> findByTypeAndStartDayGreaterThanEqual(Ride.RideType type, LocalDate date);

    /** Locks the ride row so two guests can't take the last seat at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Ride r where r.rideId = :rideId")
    Optional<Ride> findByIdForUpdate(@Param("rideId") Long rideId);
}
