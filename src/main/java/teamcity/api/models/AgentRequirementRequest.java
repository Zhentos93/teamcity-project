package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AgentRequirementRequest extends BaseModel {
    // TODO - ENUM
    private String type;                 // "equals", "exists", "contains" и т.д.
    private PropertiesDto properties;
}
