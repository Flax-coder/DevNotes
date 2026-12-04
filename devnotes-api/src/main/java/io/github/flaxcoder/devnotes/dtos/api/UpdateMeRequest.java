package io.github.flaxcoder.devnotes.dtos.api;

import io.github.flaxcoder.devnotes.dtos.validation.ValidPassword;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UpdateMeRequest {

    @NotBlank
    @Size(max = 100)
    public String username;

    /** Handle pubblico (facoltativo: null = non modificarlo). Le regole complete sono in Handles. */
    @Size(max = 30)
    public String handle;

    @NotBlank
    @Email
    @Size(max = 100)
    public String email;

    /** Nuova password (facoltativa): se presente serve currentPassword. */
    @ValidPassword(message = "La nuova password deve avere almeno 8 caratteri")
    public String password;

    /** Password attuale: obbligatoria per cambiare email o password. */
    public String currentPassword;

    @Size(max = 500)
    public String bio;

    @Size(max = 255)
    public String roleTitle;

    @Size(max = 255)
    public String githubUrl;

    @Size(max = 255)
    public String linkedinUrl;

    @Size(max = 255)
    public String portfolioUrl;
}
