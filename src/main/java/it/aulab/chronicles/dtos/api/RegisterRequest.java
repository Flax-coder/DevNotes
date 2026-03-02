package it.aulab.chronicles.dtos.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class RegisterRequest {
  @NotEmpty
  private String username;

  @NotEmpty @Email
  private String email;

  @NotEmpty
  private String password;
}
