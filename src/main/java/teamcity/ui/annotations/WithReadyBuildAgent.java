package teamcity.ui.annotations;

import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.ui.extensions.ReadyBuildAgentExtension;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Передаёт AgentResponse выбранного готового агента; недоступность агента считается ошибкой подготовки.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(ReadyBuildAgentExtension.class)
public @interface WithReadyBuildAgent {
}
