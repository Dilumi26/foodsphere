package com.foodsphere.user.auth;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import com.foodsphere.user.account.VehicleType;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * The licence plate and licence number are required unless the vehicle is a bicycle.
 *
 * <p>The rule depends on two fields, so it sits on the whole record instead of on one field. The
 * database has the same rule ({@code driver_profiles_licence_required}, V2).
 */
@Documented
@Target(TYPE)
@Retention(RUNTIME)
@Constraint(validatedBy = LicenceUnlessBicycle.Validator.class)
public @interface LicenceUnlessBicycle {

    String message() default "is required";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** Reports each missing value on its own field, so the app can mark the right box. */
    class Validator implements ConstraintValidator<LicenceUnlessBicycle, RegisterDriverRequest> {

        @Override
        public boolean isValid(RegisterDriverRequest request, ConstraintValidatorContext context) {
            if (request == null || VehicleType.BICYCLE.name().equals(request.vehicleType())) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            boolean plate = present(request.licencePlate(), "licencePlate", context);
            boolean number = present(request.licenceNumber(), "licenceNumber", context);
            return plate && number;
        }

        private static boolean present(String value, String field, ConstraintValidatorContext context) {
            if (value != null) {
                return true;
            }
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode(field)
                    .addConstraintViolation();
            return false;
        }
    }
}
