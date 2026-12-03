package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class BuildTriggerResponse extends BaseModel {
    private String id;                  // "TRIGGER_5"
    private BuildTriggerType type;
    private PropertiesDto properties;
}
