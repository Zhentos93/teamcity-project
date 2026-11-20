package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class VcsRootEntry extends BaseModel {
    private String id;

    @JsonProperty("vcs-root")
    private VcsRootRef vcsRoot;

    public String vcsRootId() {
        return vcsRoot == null ? null : vcsRoot.id();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record VcsRootRef(String id) {
    }
}
