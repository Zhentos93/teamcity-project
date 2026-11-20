package teamcity.api.models;

import lombok.*;
import teamcity.api.generators.GeneratingRule;

@Data
@EqualsAndHashCode(callSuper = false)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenRequest extends BaseModel {
    @GeneratingRule(regex = "qa1_token_[a-z]{6}")
    private String name;
}
