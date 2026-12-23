package hgu.tayo_be.exception;

/** The ride has no free seat for another guest. Mapped to 409 Conflict. */
public class RideFullException extends RuntimeException {
    public RideFullException(String message) {
        super(message);
    }
}
