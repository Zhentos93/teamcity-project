package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BuildResponse extends BaseModel {
    private Integer id;
    private String buildTypeId;
    private String state;
    private String status;
    private String statusText;
    private BuildCanceledInfo canceledInfo;
}
