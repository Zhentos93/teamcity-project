package teamcity.api.annotations;

import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.api.extensions.UserExtension;
import teamcity.api.models.Role;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Предусловие: перед тестом системный админ создаёт пользователя без ролей.
 * Получить его можно параметром теста: CreateUserRequest user (там username и пароль).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(UserExtension.class)
public @interface WithUser {
    Role[] role() default {};
}
