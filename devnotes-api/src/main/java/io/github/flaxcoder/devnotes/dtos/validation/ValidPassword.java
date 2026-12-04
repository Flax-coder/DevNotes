package io.github.flaxcoder.devnotes.dtos.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Regole delle password nuove (registrazione, cambio dal profilo, reset):
 * almeno 8 caratteri e al massimo 72 byte, il limite di BCrypt (oltre, BCrypt ignorerebbe
 * il resto o rifiuterebbe la password). Null e "" sono validi: se la password è obbligatoria
 * lo dice @NotBlank, se è facoltativa (profilo) null vuol dire "non cambiarla".
 */
@Documented
@Constraint(validatedBy = ValidPasswordValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {
    String message() default "La password deve avere almeno 8 caratteri";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
