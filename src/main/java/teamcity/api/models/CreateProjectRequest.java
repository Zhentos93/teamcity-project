package teamcity.api.models;

import lombok.*;
import teamcity.api.generators.GeneratingRule;

@Data
@EqualsAndHashCode(callSuper = false)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProjectRequest extends BaseModel {
    @GeneratingRule(regex = "QA1 Project [A-Z]{4}[0-9]{4}")
    private String name;
}
