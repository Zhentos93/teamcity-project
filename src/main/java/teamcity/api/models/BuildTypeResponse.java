package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class BuildTypeResponse extends BaseModel {
    private String id;
    private String name;
    private String projectId;
    private String projectName;
    private String href;
    private String webUrl;
    private Boolean paused;
}
