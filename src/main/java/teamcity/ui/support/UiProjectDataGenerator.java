package teamcity.ui.support;

import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateProjectRequest;

import java.util.Locale;

public final class UiProjectDataGenerator {
    private static final String PROJECT_NAME_PREFIX = "Uiprj";

    private UiProjectDataGenerator() {
    }

    /**
     * Генерирует имя из латинских букв и цифр с одной начальной заглавной буквой.
     * Для такого имени мастер TeamCity формирует ID, совпадающий с именем проекта.
     */
    public static CreateProjectRequest generate() {
        CreateProjectRequest project = RandomModelGenerator.generate(CreateProjectRequest.class);
        project.setName(PROJECT_NAME_PREFIX + project.getName()
                .replace(" ", "")
                .toLowerCase(Locale.ROOT));
        return project;
    }
}
