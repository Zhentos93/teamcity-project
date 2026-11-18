package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BuildStepResponse extends BaseModel {
    private String id;              // "RUNNER_4"
    private String name;            // приходит "" — не проверяйте isNotBlank
    private BuildStepType type;
    private PropertiesDto properties;
}
