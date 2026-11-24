package teamcity.api.annotations;

import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.api.extensions.PreconditionsExtension;
import teamcity.api.models.Role;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Предусловие: перед тестом создаётся проект.
 * Получить его можно параметром теста: ProjectResponse project.
 * createdBy - от чьего имени создавать (по умолчанию системный админ).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(PreconditionsExtension.class)
public @interface WithProject {
    Role createdBy() default Role.SYSTEM_ADMIN;
}
