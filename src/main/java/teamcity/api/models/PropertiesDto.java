package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL) // count=null не уйдёт в запросе
@JsonIgnoreProperties(ignoreUnknown = true)
public class PropertiesDto {
    private Integer count;          // приходит только в ответе
    private List<Property> property; // имя поля = имя в JSON, единственное число!
}
