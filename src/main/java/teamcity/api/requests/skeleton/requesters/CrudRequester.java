package teamcity.api.requests.skeleton.requesters;

import io.qameta.allure.Allure;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import teamcity.api.models.BaseModel;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.HttpRequest;
import teamcity.api.requests.skeleton.interfaces.CrudEndpointInterface;

import java.util.Map;

import static io.restassured.RestAssured.given;

public class CrudRequester extends HttpRequest implements CrudEndpointInterface {

    public CrudRequester(
            RequestSpecification requestSpecification, Endpoint endpoint, ResponseSpecification responseSpecification) {
        super(requestSpecification, endpoint, responseSpecification);
    }

    @Override
    public ValidatableResponse post(BaseModel model) {
        return post(Map.of(), model);
    }

    @Override
    public ValidatableResponse post(Map<String, ?> pathParameters, BaseModel model) {
        return Allure.step("POST запрос на " + endpoint.getUrl(), () -> {
            return request(pathParameters, model)
                    .post(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }

    @Override
    public ValidatableResponse get(Map<String, ?> pathParameters) {
        return Allure.step("GET запрос на " + endpoint.getUrl(), () -> {
            return request(pathParameters, null)
                    .get(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }

    @Override
    public ValidatableResponse get(Map<String, ?> pathParameters, Map<String, ?> queryParameters) {
        return Allure.step("GET запрос на " + endpoint.getUrl(), () -> {
            return request(pathParameters, null)
                    .queryParams(queryParameters)
                    .get(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }

    @Override
    public ValidatableResponse put(BaseModel model) {
        return put(Map.of(), model);
    }

    @Override
    public ValidatableResponse put(Map<String, ?> pathParameters, BaseModel model) {
        return Allure.step("PUT запрос на " + endpoint.getUrl(), () -> {
            return request(pathParameters, model)
                    .put(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }

    @Override
    public ValidatableResponse delete(Map<String, ?> pathParameters) {
        return Allure.step("DELETE запрос на " + endpoint.getUrl(), () -> {
            return request(pathParameters, null)
                    .delete(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }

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

    // TODO - использовать методы контрактные вместо кастомных
    public ValidatableResponse putText(Map<String, ?> pathParameters, String text) {
        return Allure.step("PUT запрос с текстом на " + endpoint.getUrl(), () -> {
            return given()
                    .spec(requestSpecification)
                    .contentType(ContentType.TEXT)   // Content-Type: text/plain
                    .accept(ContentType.ANY)         // Accept: */*  (с text/plain TeamCity даёт 406)
                    .pathParams(pathParameters)
                    .body(text)
                    .put(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }

    public ValidatableResponse putWithoutBody(Map<String, ?> pathParameters) {
        return Allure.step("PUT запрос без тела на " + endpoint.getUrl(), () -> {
            return request(pathParameters, null)
                    .put(endpoint.getUrl())
                    .then()
                    .assertThat()
                    .spec(responseSpecification);
        });
    }
}
