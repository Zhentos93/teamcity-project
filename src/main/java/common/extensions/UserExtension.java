package common.extensions;

import common.annotations.WithUser;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.Locator;
import teamcity.api.requests.steps.AdminSteps;

public class UserExtension implements BeforeEachCallback, ParameterResolver {
    private static final Namespace NAMESPACE = Namespace.create(UserExtension.class);
    private static final String GLOBAL_SCOPE = "g";

    @Override
    public void beforeEach(ExtensionContext context) {
        WithUser annotation = context.getRequiredTestMethod().getAnnotation(WithUser.class);
        AdminSteps adminSteps = new AdminSteps();

        CreateUserRequest user;
        if (annotation.role().length == 0) {
            user = RandomModelGenerator.generate(CreateUserRequest.class);
            adminSteps.createUser(user);
        } else {
            String scope = annotation.projectId().isBlank() ? GLOBAL_SCOPE : Locator.PROJECT.of(annotation.projectId());
            user = adminSteps.createUserWithRole(annotation.role()[0], scope);
        }

        context.getStore(NAMESPACE).put(CreateUserRequest.class, user);
    }

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == CreateUserRequest.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        return context.getStore(NAMESPACE).get(CreateUserRequest.class);
    }
}
