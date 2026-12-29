package org.egov.web.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import org.springframework.validation.annotation.Validated;

@Validated
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AttendanceBulkApprovalResult {

    @JsonProperty("registerId")
    private String registerId;

    @JsonProperty("status")
    private AttendanceBulkApprovalStatus status;

    @JsonProperty("message")
    private String message;

    @JsonProperty("errorCode")
    private String errorCode;

    @JsonProperty("reviewStatusBefore")
    private String reviewStatusBefore;

    @JsonProperty("reviewStatusAfter")
    private String reviewStatusAfter;

    @JsonProperty("idempotent")
    private Boolean idempotent;
}

