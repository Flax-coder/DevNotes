package io.github.flaxcoder.devnotes.dtos.api;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImageApiDto {
    private Long id;
    private String path;
}
