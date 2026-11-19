package teamcity.api.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import teamcity.api.generators.GeneratingRule;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BuildCancelRequest extends BaseModel {
    @GeneratingRule(regex = "Canceling a queued build")
    private String comment;

    @GeneratingRule(regex = "false")
    private boolean readdIntoQueue;
}
