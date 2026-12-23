package hgu.tayo_be.user;

import lombok.Data;

@Data
public class CreateUserRequest {
    private String name;
    private String email;
    private String bankAccount;
    private String carNum;
}