package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AgentResponse extends BaseModel {

    private Integer id;
    private String name;
    private Boolean connected;
    private Boolean enabled;
    private Boolean authorized;
    private String href;
    private AgentPoolResponse.Pool pool;
}
