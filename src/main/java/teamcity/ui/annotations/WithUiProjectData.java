package teamcity.ui.annotations;

import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.ui.extensions.UiProjectDataExtension;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Готовит CreateProjectRequest и очистку перед созданием проекта через UI, не создавая проект через API.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(UiProjectDataExtension.class)
public @interface WithUiProjectData {
}
