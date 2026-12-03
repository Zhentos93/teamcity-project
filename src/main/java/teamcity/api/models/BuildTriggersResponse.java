package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class BuildTriggersResponse extends BaseModel {
    private Integer count;
    private List<BuildTriggerResponse> trigger;   // ключ в JSON - "trigger"
}
