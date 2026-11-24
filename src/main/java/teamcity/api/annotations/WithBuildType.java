package teamcity.api.annotations;

import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.api.extensions.PreconditionsExtension;
import teamcity.api.models.Role;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Предусловие: перед тестом создаётся билд конфигурация в проекте из @WithProject.
 * Получить её можно параметром теста: BuildTypeResponse buildType.
 * createdBy - от чьего имени создавать (может отличаться от создателя проекта).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(PreconditionsExtension.class)
public @interface WithBuildType {
    Role createdBy() default Role.SYSTEM_ADMIN;
}
