package io.github.flaxcoder.devnotes.dtos.validation;

import java.nio.charset.StandardCharsets;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

    public static final int MIN_CHARS = 8;
    /** BCrypt usa al massimo 72 byte (in UTF-8 una lettera accentata o un'emoji ne occupano di più). */
    public static final int MAX_BYTES = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext ctx) {
        if (value == null || value.isEmpty()) return true;   // obbligatoria? lo dice @NotEmpty/@NotBlank
        if (value.codePointCount(0, value.length()) < MIN_CHARS) return false;   // messaggio predefinito
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            ctx.disableDefaultConstraintViolation();
            ctx.buildConstraintViolationWithTemplate("La password è troppo lunga (al massimo 72 caratteri)")
                    .addConstraintViolation();
            return false;
        }
        return true;
    }
}
