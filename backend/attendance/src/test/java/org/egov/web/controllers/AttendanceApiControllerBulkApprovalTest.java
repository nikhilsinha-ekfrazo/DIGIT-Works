package org.egov.web.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.egov.common.contract.request.RequestInfo;
import org.egov.common.contract.request.Role;
import org.egov.common.contract.request.User;
import org.egov.common.contract.response.ResponseInfo;
import org.egov.service.AttendanceBulkApprovalService;
import org.egov.service.AttendanceRegisterService;
import org.egov.util.ResponseInfoFactory;
import org.egov.web.models.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class AttendanceApiControllerBulkApprovalTest {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private AttendanceRegisterService attendanceRegisterService;

    @Mock
    private AttendanceBulkApprovalService attendanceBulkApprovalService;

    @Mock
    private ResponseInfoFactory responseInfoFactory;

    @Mock
    private HttpServletRequest servletRequest;

    @BeforeEach
    public void setup() {
        AttendanceApiController controller = new AttendanceApiController(
                objectMapper,
                servletRequest,
                responseInfoFactory,
                attendanceRegisterService,
                responseInfoFactory,
                attendanceBulkApprovalService
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("bulk approval API should return per-item summary response")
    public void bulkApproveAttendanceRegisters_shouldReturnSuccessResponse() throws Exception {
        AttendanceBulkApprovalRequest request = buildRequest();
        AttendanceBulkApprovalSummary summary = AttendanceBulkApprovalSummary.builder()
                .tenantId("pb.amritsar")
                .status("PARTIAL_SUCCESS")
                .requestedCount(2)
                .uniqueCount(2)
                .approvedCount(1)
                .alreadyApprovedCount(0)
                .duplicateCount(0)
                .invalidIdCount(0)
                .notFoundCount(1)
                .outOfScopeCount(0)
                .unauthorizedCount(0)
                .failedCount(0)
                .results(Collections.singletonList(
                        AttendanceBulkApprovalResult.builder()
                                .registerId("reg-1")
                                .status(AttendanceBulkApprovalStatus.APPROVED)
                                .build()))
                .build();

        when(attendanceBulkApprovalService.bulkApproveAttendanceRegisters(any())).thenReturn(summary);
        when(responseInfoFactory.createResponseInfoFromRequestInfo(any(), anyBoolean()))
                .thenReturn(ResponseInfo.builder().status("successful").build());

        mockMvc.perform(post("/v1/bulk/_approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bulkApproval.status").value("PARTIAL_SUCCESS"))
                .andExpect(jsonPath("$.bulkApproval.requestedCount").value(2))
                .andExpect(jsonPath("$.bulkApproval.results[0].registerId").value("reg-1"))
                .andExpect(jsonPath("$.bulkApproval.results[0].status").value("APPROVED"));
    }

    private AttendanceBulkApprovalRequest buildRequest() {
        Role role = new Role(1L, "PROXIMITY_SUPERVISOR", "PROXIMITY_SUPERVISOR", "pb.amritsar");
        User user = User.builder().id(101L).uuid("user-uuid").roles(Collections.singletonList(role)).build();
        RequestInfo requestInfo = RequestInfo.builder()
                .apiId("attendance")
                .ver("1")
                .action("bulk-approve")
                .msgId("msg-1")
                .ts(System.currentTimeMillis())
                .userInfo(user)
                .build();

        AttendanceBulkApprovalDetails details = AttendanceBulkApprovalDetails.builder()
                .tenantId("pb.amritsar")
                .registerIds(java.util.List.of("reg-1", "reg-2"))
                .build();

        return AttendanceBulkApprovalRequest.builder()
                .requestInfo(requestInfo)
                .bulkApproval(details)
                .build();
    }
}
