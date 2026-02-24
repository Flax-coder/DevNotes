package it.aulab.chronicles.dtos.api;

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

}
