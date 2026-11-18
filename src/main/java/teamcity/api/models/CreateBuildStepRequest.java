package teamcity.api.models;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CreateBuildStepRequest extends BaseModel {
    private BuildStepType type;            // "Maven"
    private String name;            // опционально, TeamCity сам сгенерирует
    private PropertiesDto properties;
}
