package org.egov.service;

import org.egov.common.contract.request.RequestInfo;
import org.egov.common.contract.request.Role;
import org.egov.common.contract.request.User;
import org.egov.config.AttendanceServiceConfiguration;
import org.egov.repository.RegisterRepository;
import org.egov.tracer.model.CustomException;
import org.egov.web.models.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AttendanceBulkApprovalServiceTest {

    @Mock
    private AttendanceRegisterService attendanceRegisterService;

    @Mock
    private AttendanceServiceConfiguration attendanceServiceConfiguration;

    @Mock
    private RegisterRepository registerRepository;

    @InjectMocks
    private AttendanceBulkApprovalService attendanceBulkApprovalService;

    @BeforeEach
    public void setup() {
        lenient().when(attendanceServiceConfiguration.getAttendanceBulkApprovalAllowedRoles())
                .thenReturn("PROXIMITY_SUPERVISOR,FIELD_SUPERVISOR");
        lenient().when(attendanceServiceConfiguration.getAttendanceBulkApprovalMaxBatchSize()).thenReturn(500);
    }

    @Test
    @DisplayName("Should throw when register id list is empty")
    public void bulkApproveAttendanceRegisters_shouldThrowForEmptyRegisterIds() {
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR", Collections.emptyList(), null, null);
        CustomException exception = assertThrows(CustomException.class,
                () -> attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request));
        assertEquals("EMPTY_REGISTER_IDS", exception.getCode());
    }

    @Test
    @DisplayName("Should throw when caller role is not allowed")
    public void bulkApproveAttendanceRegisters_shouldThrowForUnauthorizedRole() {
        AttendanceBulkApprovalRequest request = buildRequest("CAMPAIGN_MANAGER",
                Collections.singletonList("reg-1"), null, null);
        CustomException exception = assertThrows(CustomException.class,
                () -> attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request));
        assertEquals("UNAUTHORIZED_ROLE", exception.getCode());
    }

    @Test
    @DisplayName("Should enforce max bulk batch size")
    public void bulkApproveAttendanceRegisters_shouldThrowForBatchLimit() {
        when(attendanceServiceConfiguration.getAttendanceBulkApprovalMaxBatchSize()).thenReturn(1);
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR",
                List.of("reg-1", "reg-2"), null, null);
        CustomException exception = assertThrows(CustomException.class,
                () -> attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request));
        assertEquals("BATCH_SIZE_EXCEEDED", exception.getCode());
    }

    @Test
    @DisplayName("Should return not found result for unknown register ids")
    public void bulkApproveAttendanceRegisters_shouldMarkNotFound() {
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR",
                Collections.singletonList("reg-unknown"), null, null);
        when(registerRepository.getRegister(any())).thenReturn(Collections.emptyList());

        AttendanceBulkApprovalSummary summary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request);

        assertEquals("FAILED", summary.getStatus());
        assertEquals(1, summary.getNotFoundCount());
        assertEquals(1, summary.getResults().size());
        assertEquals(AttendanceBulkApprovalStatus.NOT_FOUND, summary.getResults().get(0).getStatus());
    }

    @Test
    @DisplayName("Should map concurrent approval race to already approved result")
    public void bulkApproveAttendanceRegisters_shouldHandleConcurrentApproval() {
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR",
                Collections.singletonList("reg-1"), null, null);

        AttendanceRegister register = buildRegister("reg-1", "pb.amritsar", "cmp-1", "loc-1", "PENDINGFORAPPROVAL");
        when(registerRepository.getRegister(any()))
                .thenReturn(Collections.singletonList(register));

        doAnswer(invocation -> {
            throw new CustomException("ATTENDANCE_REGISTER_REVIEW_STATUS_APPROVED", "already approved");
        }).when(attendanceRegisterService).updateAttendanceRegister(any());

        AttendanceBulkApprovalSummary summary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request);

        assertEquals("SUCCESS", summary.getStatus());
        assertEquals(1, summary.getAlreadyApprovedCount());
        assertEquals(AttendanceBulkApprovalStatus.ALREADY_APPROVED, summary.getResults().get(0).getStatus());
        assertTrue(summary.getResults().get(0).getIdempotent());
    }

    @Test
    @DisplayName("Should mark already approved registers as idempotent")
    public void bulkApproveAttendanceRegisters_shouldMarkAlreadyApproved() {
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR",
                Collections.singletonList("reg-1"), null, null);

        AttendanceRegister approvedRegister = buildRegister("reg-1", "pb.amritsar", "cmp-1", "loc-1", "APPROVED");
        when(registerRepository.getRegister(any())).thenReturn(Collections.singletonList(approvedRegister));

        AttendanceBulkApprovalSummary summary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request);

        assertEquals("SUCCESS", summary.getStatus());
        assertEquals(0, summary.getApprovedCount());
        assertEquals(1, summary.getAlreadyApprovedCount());
        assertEquals(AttendanceBulkApprovalStatus.ALREADY_APPROVED, summary.getResults().get(0).getStatus());
        assertTrue(summary.getResults().get(0).getIdempotent());
        verify(attendanceRegisterService, never()).updateAttendanceRegister(any());
    }

    @Test
    @DisplayName("Should treat retry after successful approval as already approved")
    public void bulkApproveAttendanceRegisters_shouldHandleRetryAfterSuccess() {
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR",
                Collections.singletonList("reg-1"), null, null);

        AttendanceRegister pendingRegister = buildRegister("reg-1", "pb.amritsar", "cmp-1", "loc-1", "PENDINGFORAPPROVAL");
        AttendanceRegister approvedRegister = buildRegister("reg-1", "pb.amritsar", "cmp-1", "loc-1", "APPROVED");

        when(registerRepository.getRegister(any())).thenReturn(
                Collections.singletonList(pendingRegister),
                Collections.singletonList(approvedRegister)
        );
        doAnswer(invocation -> invocation.getArgument(0)).when(attendanceRegisterService).updateAttendanceRegister(any());

        AttendanceBulkApprovalSummary firstSummary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request);
        AttendanceBulkApprovalSummary secondSummary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request);

        assertEquals("SUCCESS", firstSummary.getStatus());
        assertEquals(1, firstSummary.getApprovedCount());
        assertEquals(0, firstSummary.getAlreadyApprovedCount());
        assertEquals(AttendanceBulkApprovalStatus.APPROVED, firstSummary.getResults().get(0).getStatus());

        assertEquals("SUCCESS", secondSummary.getStatus());
        assertEquals(0, secondSummary.getApprovedCount());
        assertEquals(1, secondSummary.getAlreadyApprovedCount());
        assertEquals(AttendanceBulkApprovalStatus.ALREADY_APPROVED, secondSummary.getResults().get(0).getStatus());
        assertTrue(secondSummary.getResults().get(0).getIdempotent());
    }

    @Test
    @DisplayName("Should allow request exactly at max batch size")
    public void bulkApproveAttendanceRegisters_shouldAllowMaxBatchBoundary() {
        when(attendanceServiceConfiguration.getAttendanceBulkApprovalMaxBatchSize()).thenReturn(2);
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR",
                List.of("reg-1", "reg-2"), null, null);
        when(registerRepository.getRegister(any())).thenReturn(Collections.emptyList());

        AttendanceBulkApprovalSummary summary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request);

        assertEquals("FAILED", summary.getStatus());
        assertEquals(2, summary.getRequestedCount());
        assertEquals(2, summary.getUniqueCount());
        assertEquals(2, summary.getNotFoundCount());
        assertEquals(0, summary.getApprovedCount());
    }

    @Test
    @DisplayName("Should return per-item mixed outcomes with partial success summary")
    public void bulkApproveAttendanceRegisters_shouldReturnMixedOutcomes() {
        List<String> registerIds = List.of("reg-1", "reg-1", "reg-2", "reg-3", "reg-4", "", "reg-5");
        AttendanceBulkApprovalRequest request = buildRequest("PROXIMITY_SUPERVISOR", registerIds, "cmp-1", "loc-1");

        List<AttendanceRegister> registersFromDB = new ArrayList<>();
        registersFromDB.add(buildRegister("reg-1", "pb.amritsar", "cmp-1", "loc-1", "PENDINGFORAPPROVAL"));
        registersFromDB.add(buildRegister("reg-2", "pb.amritsar", "cmp-1", "loc-1", "APPROVED"));
        registersFromDB.add(buildRegister("reg-3", "pb.amritsar", "cmp-2", "loc-1", "PENDINGFORAPPROVAL"));
        registersFromDB.add(buildRegister("reg-4", "pb.amritsar", "cmp-1", "loc-2", "PENDINGFORAPPROVAL"));
        registersFromDB.add(buildRegister("reg-5", "pb.amritsar", "cmp-1", "loc-1", "PENDINGFORAPPROVAL"));

        when(registerRepository.getRegister(any())).thenReturn(registersFromDB);
        doAnswer(invocation -> {
            AttendanceRegisterRequest updateRequest = invocation.getArgument(0);
            String registerId = updateRequest.getAttendanceRegister().get(0).getId();
            if ("reg-5".equals(registerId)) {
                throw new CustomException("INVALID_REGISTER_MODIFY", "The user does not have permission");
            }
            return updateRequest;
        }).when(attendanceRegisterService).updateAttendanceRegister(any());

        AttendanceBulkApprovalSummary summary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(request);

        assertEquals("PARTIAL_SUCCESS", summary.getStatus());
        assertEquals(7, summary.getRequestedCount());
        assertEquals(6, summary.getUniqueCount());
        assertEquals(1, summary.getApprovedCount());
        assertEquals(1, summary.getAlreadyApprovedCount());
        assertEquals(1, summary.getDuplicateCount());
        assertEquals(1, summary.getInvalidIdCount());
        assertEquals(2, summary.getOutOfScopeCount());
        assertEquals(1, summary.getUnauthorizedCount());
        assertEquals(0, summary.getFailedCount());
        assertEquals(7, summary.getResults().size());
    }

    private AttendanceBulkApprovalRequest buildRequest(String roleCode,
                                                       List<String> registerIds,
                                                       String campaignNumber,
                                                       String localityCode) {
        Role role = new Role(1L, roleCode, roleCode, "pb.amritsar");
        User user = User.builder()
                .id(1001L)
                .uuid("user-uuid-1")
                .roles(Collections.singletonList(role))
                .build();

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
                .registerIds(registerIds)
                .campaignNumber(campaignNumber)
                .localityCode(localityCode)
                .build();

        return AttendanceBulkApprovalRequest.builder()
                .requestInfo(requestInfo)
                .bulkApproval(details)
                .build();
    }

    private AttendanceRegister buildRegister(String id,
                                             String tenantId,
                                             String campaignNumber,
                                             String localityCode,
                                             String reviewStatus) {
        return AttendanceRegister.builder()
                .id(id)
                .tenantId(tenantId)
                .name("register-" + id)
                .referenceId("ref-" + id)
                .serviceCode("service-code")
                .startDate(BigDecimal.valueOf(1700000000000L))
                .endDate(BigDecimal.valueOf(1700003600000L))
                .status(Status.ACTIVE)
                .campaignNumber(campaignNumber)
                .localityCode(localityCode)
                .reviewStatus(reviewStatus)
                .isDeleted(false)
                .build();
    }
}
