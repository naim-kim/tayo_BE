package hgu.tayo_be.ride;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** Partial update: null fields are left unchanged. */
@Data
public class UpdateRideRequest {
    private Ride.RideType type;
    private LocalDate startDay;
    private LocalDate endDay;

    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "must be HH:mm")
    private String departureTime;

    @Size(max = Ride.MAX_STOPS)
    private List<String> stops;

    @Size(max = 500)
    private String announcement;

    @PositiveOrZero
    private Integer price;

    @Min(1)
    @Max(Ride.MAX_SEATS)
    private Integer guestNumber;
}
