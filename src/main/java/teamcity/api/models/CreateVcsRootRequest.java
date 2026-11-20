package teamcity.api.models;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CreateVcsRootRequest extends BaseModel {
    private final String id;
    private final String name;
    private final String vcsName;
    private final ProjectRef project;
    private final PropertiesDto properties;
}
