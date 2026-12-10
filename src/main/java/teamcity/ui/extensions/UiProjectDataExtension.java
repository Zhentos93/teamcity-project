package teamcity.ui.extensions;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.requests.steps.ProjectSteps;
import teamcity.ui.support.UiProjectDataGenerator;

public class UiProjectDataExtension implements ParameterResolver {
    private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(UiProjectDataExtension.class);

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == CreateProjectRequest.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        return context.getStore(NAMESPACE).getOrComputeIfAbsent(CreateProjectRequest.class, key -> {
            CreateProjectRequest project = UiProjectDataGenerator.generate();
            ProjectSteps.registerUiCreationCleanup(project.getName());
            return project;
        }, CreateProjectRequest.class);
    }
}
