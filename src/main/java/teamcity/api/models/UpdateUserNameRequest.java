package teamcity.api.models;

import teamcity.api.generators.GeneratingRule;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
public class UpdateUserNameRequest extends BaseModel {
    @GeneratingRule(regex = "QA User [A-Z]{4}[0-9]{3}")
    private String name;
}
