package hgu.tayo_be.guest;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class CreateGuestRequest {
    @NotNull
    private UUID userId;

    @NotNull
    private Long rideId;
}
