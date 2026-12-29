package com.foodsphere.user.common;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * The password rules from agreement §4, in one place: every request that sets a password uses
 * this annotation, so the rules cannot drift apart. Each broken rule reports its own message.
 */
@NotNull(message = "is required")
@Size(min = 8, max = 72, message = "must be 8 to 72 characters")
@MaxUtf8Bytes(value = 72, message = "is too long: use fewer non-English characters")
@Pattern(regexp = "(?s)(?=.*\\p{L})(?=.*\\d).*",
        message = "must contain at least one letter and one digit")
@Documented
@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
@Constraint(validatedBy = {})
public @interface ValidPassword {

    String message() default "is not a valid password";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
