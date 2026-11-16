package teamcity.api.models;

import teamcity.api.generators.GeneratingRule;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@EqualsAndHashCode(callSuper = false)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProjectRequest extends BaseModel {
    @GeneratingRule(regex = "QA1 Project [A-Z]{4}[0-9]{4}")
    private String name;
}
