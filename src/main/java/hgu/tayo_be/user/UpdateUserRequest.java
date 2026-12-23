package hgu.tayo_be.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Partial update: null fields are left unchanged. */
@Data
public class UpdateUserRequest {
    @Size(max = 50)
    @Pattern(regexp = ".*\\S.*", message = "must not be blank")
    private String name;

    @Size(max = 100)
    private String bankAccount;

    @Size(max = 20)
    private String carNum;
}
