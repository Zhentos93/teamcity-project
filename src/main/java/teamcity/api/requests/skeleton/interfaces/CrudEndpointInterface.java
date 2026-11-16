package teamcity.api.requests.skeleton.interfaces;

import teamcity.api.models.BaseModel;

import java.util.Map;

public interface CrudEndpointInterface {
    Object post(BaseModel model);

    Object get(Map<String, ?> pathParameters);
}
