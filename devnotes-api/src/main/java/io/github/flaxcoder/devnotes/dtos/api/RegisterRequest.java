package io.github.flaxcoder.devnotes.dtos.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class RegisterRequest {
  /** Nome visualizzato (es. "Mario Rossi"). */
  @NotEmpty
  @Size(max = 100)
  private String username;

  /** Handle pubblico (es. "mario_rossi"); se manca viene generato dal nome. */
  @Size(max = 30)
  private String handle;

  @NotEmpty @Email
  private String email;

  @NotEmpty
  private String password;
}
