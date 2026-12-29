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
public class AttendanceBulkApprovalSummary {

    @JsonProperty("tenantId")
    private String tenantId;

    @JsonProperty("campaignNumber")
    private String campaignNumber;

    @JsonProperty("localityCode")
    private String localityCode;

    @JsonProperty("actor")
    private String actor;

    @JsonProperty("processedAt")
    private Long processedAt;

    @JsonProperty("status")
    private String status;

    @JsonProperty("requestedCount")
    private Integer requestedCount;

    @JsonProperty("uniqueCount")
    private Integer uniqueCount;

    @JsonProperty("approvedCount")
    private Integer approvedCount;

    @JsonProperty("alreadyApprovedCount")
    private Integer alreadyApprovedCount;

    @JsonProperty("duplicateCount")
    private Integer duplicateCount;

    @JsonProperty("invalidIdCount")
    private Integer invalidIdCount;

    @JsonProperty("notFoundCount")
    private Integer notFoundCount;

    @JsonProperty("outOfScopeCount")
    private Integer outOfScopeCount;

    @JsonProperty("unauthorizedCount")
    private Integer unauthorizedCount;

    @JsonProperty("failedCount")
    private Integer failedCount;

    @JsonProperty("results")
    private List<AttendanceBulkApprovalResult> results;
}

