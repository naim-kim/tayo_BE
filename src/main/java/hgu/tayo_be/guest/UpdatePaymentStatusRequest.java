package hgu.tayo_be.guest;
import lombok.Data;

@Data
public class UpdatePaymentStatusRequest {
    private Guest.PaymentStatus paymentStatus;
}