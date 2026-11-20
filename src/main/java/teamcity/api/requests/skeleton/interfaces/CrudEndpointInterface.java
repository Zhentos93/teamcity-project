package teamcity.api.requests.skeleton.interfaces;

import teamcity.api.models.BaseModel;

import java.util.Map;

public interface CrudEndpointInterface {
    Object post(BaseModel model);

    Object post(Map<String, ?> pathParameters, BaseModel model);

    Object get(Map<String, ?> pathParameters);

    Object get(
            Map<String, ?> pathParameters,
            Map<String, ?> queryParameters);

    Object put(BaseModel model);

    Object put(Map<String, ?> pathParameters, BaseModel model);

    Object delete(Map<String, ?> pathParameters);
}