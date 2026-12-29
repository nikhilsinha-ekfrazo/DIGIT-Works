package org.egov.web.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.egov.Main;
import org.egov.TestConfiguration;
import org.egov.common.contract.request.RequestInfo;
import org.egov.common.contract.request.Role;
import org.egov.common.contract.request.User;
import org.egov.common.contract.response.ResponseInfo;
import org.egov.service.AttendanceBulkApprovalService;
import org.egov.service.AttendanceRegisterService;
import org.egov.util.ResponseInfoFactory;
import org.egov.web.models.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ContextConfiguration(classes = Main.class)
@WebMvcTest(AttendanceApiController.class)
@Import(TestConfiguration.class)
@AutoConfigureMockMvc
public class AttendanceApiControllerBulkApprovalTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AttendanceRegisterService attendanceRegisterService;

    @MockBean
    private AttendanceBulkApprovalService attendanceBulkApprovalService;

    @MockBean
    private ResponseInfoFactory responseInfoFactory;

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
