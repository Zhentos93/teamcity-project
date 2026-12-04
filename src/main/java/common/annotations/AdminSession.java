package common.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Метка: перед тестом войти в TeamCity в браузере под системным админом.
 * Работу делает AdminSessionExtension, подключённое на BaseUITest.
 * Без метки тест начинается с неавторизованного браузера.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminSession {
}
