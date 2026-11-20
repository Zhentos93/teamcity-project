package teamcity.api.models;

import lombok.*;
import teamcity.api.generators.GeneratingRule;

@Data
@EqualsAndHashCode(callSuper = false)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectParameterRequest extends BaseModel {
    @GeneratingRule(regex = "qa1\\.param\\.[a-z]{6}")
    private String name;

    @GeneratingRule(regex = "value[0-9]{4}")
    private String value;
}
