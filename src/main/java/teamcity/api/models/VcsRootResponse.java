package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class VcsRootResponse extends BaseModel {
    private String id;
    private String name;
    private String vcsName;
    private String href;
    private ProjectRef project;
    private PropertiesDto properties;
}
