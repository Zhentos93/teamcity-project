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
public class CreateUserRequest extends BaseModel {
    @GeneratingRule(regex = "qa1_[a-z]{6}[0-9]{4}")
    private String username;

    @GeneratingRule(regex = "[A-Z]{2}[a-z]{6}[0-9]{3}[!@#$%]")
    private String password;
}
