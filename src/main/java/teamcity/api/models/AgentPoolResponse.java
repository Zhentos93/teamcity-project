package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AgentPoolResponse extends BaseModel {

    private Integer id;
    private String name;
    private String href;
    private Projects projects;
    private Pool pool;

    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Projects {
        private Integer count;
        private List<ProjectResponse> project;
    }

    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Pool {
        private Integer id;
        private String name;
    }
}
