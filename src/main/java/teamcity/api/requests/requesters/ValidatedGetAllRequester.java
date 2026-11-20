package teamcity.api.requests.requesters;

import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import teamcity.api.models.BaseModel;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.interfaces.GetAllEndpointInterface;

import java.util.Map;

public class ValidatedGetAllRequester<T extends BaseModel> implements GetAllEndpointInterface {
    private final Endpoint endpoint;
    private final GetAllRequester requester;

    public ValidatedGetAllRequester(RequestSpecification requestSpecification,
                                    Endpoint endpoint,
                                    ResponseSpecification responseSpecification) {
        this.endpoint = endpoint;
        this.requester = new GetAllRequester(requestSpecification, endpoint, responseSpecification);
    }

    @Override
    public T getAll(Map<String, String> pathParams) {
        return extract(requester.getAll(pathParams));
    }

    @SuppressWarnings("unchecked")
    private T extract(ValidatableResponse response) {
        return (T) response.extract().as(endpoint.getResponseModel());
    }
}
