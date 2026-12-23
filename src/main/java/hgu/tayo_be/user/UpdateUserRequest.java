package hgu.tayo_be.user;

import lombok.Data;

@Data
public class UpdateUserRequest {
    private String name;
    private String bankAccount;
    private String carNum;
}