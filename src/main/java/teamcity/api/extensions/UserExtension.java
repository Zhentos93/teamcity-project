package teamcity.api.extensions;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.steps.AdminSteps;

public class UserExtension implements BeforeEachCallback, ParameterResolver {
    private static final Namespace NAMESPACE = Namespace.create(UserExtension.class);

    @Override
    public void beforeEach(ExtensionContext context) {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        new AdminSteps().createUser(user);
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
