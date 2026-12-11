package teamcity.api.requests.skeleton.requesters;

import io.qameta.allure.Allure;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import teamcity.api.models.BaseModel;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.HttpRequest;
import teamcity.api.requests.skeleton.interfaces.GetAllEndpointInterface;

import java.util.Map;

import static io.restassured.RestAssured.given;

public class GetAllRequester extends HttpRequest implements GetAllEndpointInterface {
    public GetAllRequester(
            RequestSpecification requestSpecification, Endpoint endpoint, ResponseSpecification responseSpecification) {
        super(requestSpecification, endpoint, responseSpecification);
    }

    @Override
    public ValidatableResponse getAll(Map<String, String> pathParameters) {
        return Allure.step("GET запрос на " + endpoint.getUrl(), () -> {
            return request(pathParameters, null)
                    .get(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }

    // метод повторяется
    private RequestSpecification request(Map<String, ?> pathParameters, BaseModel body) {
        RequestSpecification request = given().spec(requestSpecification);
        if (!pathParameters.isEmpty()) {
            request.pathParams(pathParameters);
        }
        if (body != null) {
            request.body(body);
        }
        return request;
    }
}
