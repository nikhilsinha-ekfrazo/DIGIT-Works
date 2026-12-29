package org.egov.web.models;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AttendanceBulkApprovalStatus {

    APPROVED("APPROVED"),
    ALREADY_APPROVED("ALREADY_APPROVED"),
    DUPLICATE_REQUEST("DUPLICATE_REQUEST"),
    INVALID_ID("INVALID_ID"),
    NOT_FOUND("NOT_FOUND"),
    OUT_OF_SCOPE("OUT_OF_SCOPE"),
    UNAUTHORIZED("UNAUTHORIZED"),
    FAILED("FAILED");

    private final String value;

    AttendanceBulkApprovalStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String toString() {
        return value;
    }

    @JsonCreator
    public static AttendanceBulkApprovalStatus fromValue(String text) {
        for (AttendanceBulkApprovalStatus status : AttendanceBulkApprovalStatus.values()) {
            if (status.value.equalsIgnoreCase(text)) {
                return status;
            }
        }
        return null;
    }
}

