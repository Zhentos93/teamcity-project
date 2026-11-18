package teamcity.api.requests.skeleton.interfaces;

import teamcity.api.models.BaseModel;

import java.util.Map;

public interface CrudEndpointInterface {
    Object post(BaseModel model);

    // post с параметрами
    Object post(
            Map<String, ?> pathParameters,
            BaseModel model);

    Object get(Map<String, ?> pathParameters);

    Object put(BaseModel model);

    // put с параметрами
    Object put(Map<String, ?> pathParameters, BaseModel model);

    // delete с параметрами
    Object delete(Map<String, ?> pathParameters);

}
