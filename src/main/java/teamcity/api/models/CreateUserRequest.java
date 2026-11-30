package teamcity.api.models;

import lombok.*;
import teamcity.api.generators.GeneratingRule;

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
