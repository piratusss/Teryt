package pl.apiraszewski.app.teryt.infrastructure.validation.annotation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import pl.apiraszewski.app.teryt.infrastructure.validation.TerytValidation;

/**
 * The Teryt class is an annotation used to validate TERYT codes.
 */
@Target( { FIELD, PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Constraint(validatedBy = TerytValidation.class)
public @interface Teryt {
     String message() default "Invalid TERYT code";
     Class<?>[] groups() default {};
     Class<? extends Payload>[] payload() default {};
}
