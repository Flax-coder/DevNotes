package it.aulab.chronicles.dtos.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class UpdateMeRequest {
    @NotBlank
    public String username;

    @NotBlank
    @Email
    public String email;

    public String password;
}
