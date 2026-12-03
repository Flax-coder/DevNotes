package io.github.flaxcoder.devnotes.dtos.api;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserApiDto {

    private Long id;

    private String username;

    private String email;

    private List<String> roles;

    private String bio;

    private String avatarUrl;

    private String roleTitle;

    private String githubUrl;

    private String linkedinUrl;

    private String portfolioUrl;

    private long articlesCount;

    private long reactionsReceivedCount;
    
    private long commentsReceivedCount;
}
