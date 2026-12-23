package hgu.tayo_be.guest;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdatePaymentStatusRequest {
    @NotNull
    private Guest.PaymentStatus paymentStatus;
}
