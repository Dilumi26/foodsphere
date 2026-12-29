package com.foodsphere.user.common;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * The text may be at most {@link #value()} bytes once encoded as UTF-8.
 *
 * <p>For passwords: BCrypt reads only the first 72 bytes, and Spring's encoder refuses longer
 * input with an exception. {@code @Size} counts characters, and one Sinhala or Tamil letter is
 * 3 bytes, so 72 characters can be 216 bytes. Null passes; pair with {@code @NotNull}.
 */
@Documented
@Target({FIELD, PARAMETER, ANNOTATION_TYPE})   // ANNOTATION_TYPE: used inside @ValidPassword
@Retention(RUNTIME)
@Constraint(validatedBy = MaxUtf8Bytes.Validator.class)
public @interface MaxUtf8Bytes {

    int value();

    String message() default "is too long";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** Counts the bytes. Bean Validation creates it; it is not a Spring bean. */
    class Validator implements ConstraintValidator<MaxUtf8Bytes, String> {

        private int max;

        @Override
        public void initialize(MaxUtf8Bytes annotation) {
            this.max = annotation.value();
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || value.getBytes(StandardCharsets.UTF_8).length <= max;
        }
    }
}
