package teamcity.api.extensions;

import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionConfigurationException;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import teamcity.api.annotations.WithBuildType;
import teamcity.api.annotations.WithProject;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.BuildTypeResponse;
import teamcity.api.models.CreateBuildTypeRequest;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.models.Role;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.AdminSteps;
import teamcity.api.steps.BuildTypeSteps;
import teamcity.api.steps.ProjectSteps;

/**
 * Создаёт предусловия по аннотациям @WithProject и @WithBuildType и отдаёт результат
 * в параметры теста (ProjectResponse, BuildTypeResponse).
 * <p>
 * Удалять ничего не нужно: шаги сами регистрируют удаление в TestDataStorage,
 * а TestDataCleanupExtension чистит всё после теста (под системным админом).
 */
public class PreconditionsExtension implements BeforeEachCallback, ParameterResolver {
    private static final Namespace NAMESPACE = Namespace.create(PreconditionsExtension.class);
    private static final String ROOT_SCOPE = "p:_Root";

    @Override
    public void beforeEach(ExtensionContext context) {
        WithProject withProject = context.getRequiredTestMethod().getAnnotation(WithProject.class);
        WithBuildType withBuildType = context.getRequiredTestMethod().getAnnotation(WithBuildType.class);

        if (withBuildType != null && withProject == null) {
            throw new ExtensionConfigurationException("@WithBuildType требует @WithProject: нужен проект для билд конфигурации");
        }

        ProjectResponse project = null;
        if (withProject != null) {
            project = new ProjectSteps(specFor(withProject.createdBy()))
                    .create(RandomModelGenerator.generate(CreateProjectRequest.class));
            store(context).put(ProjectResponse.class, project);
        }

        if (withBuildType != null) {
            BuildTypeResponse buildType = new BuildTypeSteps(specFor(withBuildType.createdBy()))
                    .createBuildConfiguration(project.getId(), RandomModelGenerator.generate(CreateBuildTypeRequest.class));
            store(context).put(BuildTypeResponse.class, buildType);
        }
    }

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        Class<?> type = parameter.getParameter().getType();
        return type == ProjectResponse.class || type == BuildTypeResponse.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        Class<?> type = parameter.getParameter().getType();
        Object value = store(context).get(type);
        if (value == null) {
            throw new ExtensionConfigurationException(
                    "Для параметра " + type.getSimpleName() + " нужна аннотация @WithProject / @WithBuildType на тесте");
        }
        return value;
    }

    // системный админ из Config или временный пользователь с нужной ролью
    private RequestSpecification specFor(Role role) {
        if (role == Role.SYSTEM_ADMIN) {
            return RequestSpecs.systemAdminSpec();
        }
        CreateUserRequest user = new AdminSteps().createUserWithRole(role, ROOT_SCOPE);
        return RequestSpecs.basicAuth(user.getUsername(), user.getPassword());
    }

    private ExtensionContext.Store store(ExtensionContext context) {
        return context.getStore(NAMESPACE);
    }
}
