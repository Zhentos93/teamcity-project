package common.annotations;

import common.extensions.UserExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.api.models.Role;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Предусловие: перед тестом системный админ создаёт пользователя с указанной ролью или без ролей.
 * projectId ограничивает роль указанным проектом; по умолчанию используется глобальная область.
 * Получить его можно параметром теста: CreateUserRequest user (там username и пароль).
 * login включает вход в браузере по API-сессии; по умолчанию браузер не открывается.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(UserExtension.class)
public @interface WithUser {
    Role[] role() default {};

    String projectId() default "";

    boolean login() default false;
}
