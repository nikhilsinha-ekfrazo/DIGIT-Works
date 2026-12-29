package org.egov.web.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AttendanceBulkApprovalDetails {

    @JsonProperty("tenantId")
    private String tenantId;

    @JsonProperty("registerIds")
    private List<String> registerIds;

    @JsonProperty("campaignNumber")
    private String campaignNumber;

    @JsonProperty("localityCode")
    private String localityCode;
}

