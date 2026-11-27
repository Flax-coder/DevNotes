package it.aulab.chronicles.dtos.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UpdateMeRequest {

    @NotBlank
    public String username;

    @NotBlank
    @Email
    public String email;

    public String password;

    @Size(max = 500)
    public String bio;

    public String avatarUrl;

    public String roleTitle;

    public String githubUrl;

    public String linkedinUrl;

    public String portfolioUrl;
}
