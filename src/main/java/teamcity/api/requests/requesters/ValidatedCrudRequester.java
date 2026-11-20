package teamcity.api.requests.requesters;

import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import teamcity.api.models.BaseModel;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.HttpRequest;
import teamcity.api.requests.skeleton.interfaces.CrudEndpointInterface;

import java.util.Map;

public class ValidatedCrudRequester<T extends BaseModel> extends HttpRequest implements CrudEndpointInterface {

    private final CrudRequester crudRequester;

    public ValidatedCrudRequester(
            RequestSpecification requestSpecification, Endpoint endpoint, ResponseSpecification responseSpecification) {
        super(requestSpecification, endpoint, responseSpecification);

        this.crudRequester = new CrudRequester(requestSpecification, endpoint, responseSpecification);
    }

    @Override
    public T post(BaseModel model) {
        return extract(crudRequester.post(model));
    }

    @Override
    public T post(Map<String, ?> pathParameters, BaseModel model) {
        return extract(crudRequester.post(pathParameters, model));
    }

    @Override
    public T get(Map<String, ?> pathParameters) {
        return extract(crudRequester.get(pathParameters));
    }

    @Override
    public T get(
            Map<String, ?> pathParameters,
            Map<String, ?> queryParameters) {
        return extract(crudRequester.get(pathParameters, queryParameters));
    }

    public T getWithPathAndQueryResponse(Map<String, ?> pathParameters, Map<String, ?> queryParameters) {
        return extract(crudRequester.getWithPathAndQuery(pathParameters, queryParameters));
    }

    @Override
    public T put(BaseModel model) {
        return extract(crudRequester.put(model));
    }

    @Override
    public T put(Map<String, ?> pathParameters, BaseModel model) {
        return extract(crudRequester.put(pathParameters, model));
    }

    @Override
    public Object delete(Map<String, ?> pathParameters) {
        return null;
    }

    @SuppressWarnings("unchecked")
    private T extract(ValidatableResponse response) {
        return response.extract().as((Class<T>) endpoint.getResponseModel());
    }
}
