package teamcity.api.requests.steps;

import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import teamcity.api.models.ServerResponse;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class ServerSteps {
    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public ServerResponse getServerInfo() {
        return Allure.step("Получить информацию о сервере TeamCity", () -> {
            return new ValidatedCrudRequester<ServerResponse>(
                    adminSpecification, Endpoint.SERVER, ResponseSpecs.okJson())
                    .get(Map.of());
        });
    }

    public void checkHealth() {
        Allure.step("Проверить состояние сервера TeamCity", () -> {
            new CrudRequester(
                    adminSpecification, Endpoint.HEALTH, ResponseSpecs.okJson())
                    .get(Map.of());
        });
    }
}
