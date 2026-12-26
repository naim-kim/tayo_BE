package hgu.tayo_be.guest;
import hgu.tayo_be.ride.Ride;
import hgu.tayo_be.ride.RideRepository;
import hgu.tayo_be.user.User;
import hgu.tayo_be.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hgu.tayo_be.exception.ResourceNotFoundException;
import hgu.tayo_be.exception.AlreadyExistsException;
import hgu.tayo_be.exception.RideFullException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GuestService {

    private final GuestRepository guestRepository;
    private final UserRepository userRepository;
    private final RideRepository rideRepository;

    @Transactional
    public GuestDTO addGuestToRide(CreateGuestRequest request) {
        // Must be the first read: on MySQL (REPEATABLE READ) an earlier plain SELECT would fix the
        // snapshot, and the checks below would miss guests who joined while this call waited for the lock.
        Ride ride = rideRepository.findByIdForUpdate(request.getRideId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found with id: " + request.getRideId()));

        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + request.getUserId()));

        if (guestRepository.existsByUserAndRide(user, ride)) {
            throw new AlreadyExistsException("User is already a guest in this ride");
        }

        if (guestRepository.countByRide(ride) >= ride.getGuestNumber()) {
            throw new RideFullException("Ride is already full (" + ride.getGuestNumber() + " seats)");
        }

        Guest guest = Guest.builder()
                .user(user)
                .ride(ride)
                .paymentStatus(Guest.PaymentStatus.PENDING)
                .build();

        Guest savedGuest = guestRepository.save(guest);
        return mapToDTO(savedGuest);
    }

    public GuestDTO getGuestById(UUID guestId) {
        Guest guest = guestRepository.findById(guestId)
                .orElseThrow(() -> new ResourceNotFoundException("Guest not found with id: " + guestId));
        return mapToDTO(guest);
    }

    public List<GuestDTO> getGuestsByRide(Long rideId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found with id: " + rideId));

        List<Guest> guests = guestRepository.findByRide(ride);
        return guests.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public List<GuestDTO> getGuestsByUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        List<Guest> guests = guestRepository.findByUser(user);
        return guests.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public GuestDTO updatePaymentStatus(UUID guestId, UpdatePaymentStatusRequest request) {
        Guest guest = guestRepository.findById(guestId)
                .orElseThrow(() -> new ResourceNotFoundException("Guest not found with id: " + guestId));

        guest.setPaymentStatus(request.getPaymentStatus());
        Guest updatedGuest = guestRepository.save(guest);
        return mapToDTO(updatedGuest);
    }

    @Transactional
    public void removeGuestFromRide(UUID guestId) {
        if (!guestRepository.existsById(guestId)) {
            throw new ResourceNotFoundException("Guest not found with id: " + guestId);
        }
        guestRepository.deleteById(guestId);
    }

    private GuestDTO mapToDTO(Guest guest) {
        return GuestDTO.builder()
                .guestId(guest.getGuestId())
                .userId(guest.getUser().getUserId())
                .rideId(guest.getRide().getRideId())
                .name(guest.getUser().getName())
                .paymentStatus(guest.getPaymentStatus())
                .build();
    }
}