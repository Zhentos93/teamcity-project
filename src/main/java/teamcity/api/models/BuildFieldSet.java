package teamcity.api.models;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum BuildFieldSet {
    QUEUE_ITEMS("count,build(id,buildTypeId,state)"),
    QUEUED_BUILD("id,buildTypeId,state"),
    CANCELLATION_INFO("id,buildTypeId,state,status,canceledInfo(text)");

    private final String value;
}
