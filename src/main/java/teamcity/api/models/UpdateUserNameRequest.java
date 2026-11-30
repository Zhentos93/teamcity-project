package teamcity.api.models;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import teamcity.api.generators.GeneratingRule;

@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
public class UpdateUserNameRequest extends BaseModel {
    @GeneratingRule(regex = "QA User [A-Z]{4}[0-9]{3}")
    private String name;
}
