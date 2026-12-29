package org.egov.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.egov.config.AttendanceServiceConfiguration;
import org.egov.repository.RegisterRepository;
import org.egov.tracer.model.CustomException;
import org.egov.util.HRMSUtil;
import org.egov.web.models.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

import static org.egov.util.AttendanceServiceConstants.ATTENDANCE_REGISTER_APPROVED;

@Service
@Slf4j
public class AttendanceBulkApprovalService {

    private final AttendanceRegisterService attendanceRegisterService;
    private final AttendanceServiceConfiguration attendanceServiceConfiguration;
    private final RegisterRepository registerRepository;

    @Autowired
    public AttendanceBulkApprovalService(AttendanceRegisterService attendanceRegisterService,
                                         AttendanceServiceConfiguration attendanceServiceConfiguration,
                                         RegisterRepository registerRepository) {
        this.attendanceRegisterService = attendanceRegisterService;
        this.attendanceServiceConfiguration = attendanceServiceConfiguration;
        this.registerRepository = registerRepository;
    }

    public AttendanceBulkApprovalSummary bulkApproveAttendanceRegisters(AttendanceBulkApprovalRequest request) {
        validateRequest(request);
        validateRole(request);

        AttendanceBulkApprovalDetails details = request.getBulkApproval();
        List<String> registerIds = details.getRegisterIds();
        String tenantId = details.getTenantId();
        String campaignNumber = details.getCampaignNumber();
        String localityCode = details.getLocalityCode();

        List<AttendanceBulkApprovalResult> results = new ArrayList<>();
        Set<String> seenRegisterIds = new HashSet<>();

        int approvedCount = 0;
        int alreadyApprovedCount = 0;
        int duplicateCount = 0;
        int invalidIdCount = 0;
        int notFoundCount = 0;
        int outOfScopeCount = 0;
        int unauthorizedCount = 0;
        int failedCount = 0;

        List<String> searchableIds = registerIds.stream()
                .filter(StringUtils::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        Map<String, AttendanceRegister> registerMap = new HashMap<>();
        if (!CollectionUtils.isEmpty(searchableIds)) {
            AttendanceRegisterSearchCriteria searchCriteria = AttendanceRegisterSearchCriteria.builder()
                    .tenantId(tenantId)
                    .ids(searchableIds)
                    .limit(searchableIds.size())
                    .offset(0)
                    .build();
            List<AttendanceRegister> registersFromDB = registerRepository.getRegister(searchCriteria);
            registerMap = registersFromDB.stream().collect(Collectors.toMap(
                    AttendanceRegister::getId,
                    register -> register,
                    (existing, ignored) -> existing
            ));
        }

        for (String registerId : registerIds) {
            if (StringUtils.isBlank(registerId)) {
                invalidIdCount++;
                results.add(AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.INVALID_ID)
                        .message("Register id is blank")
                        .errorCode("INVALID_REGISTER_ID")
                        .reviewStatusAfter(null)
                        .idempotent(false)
                        .build());
                continue;
            }

            if (!seenRegisterIds.add(registerId)) {
                duplicateCount++;
                results.add(AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.DUPLICATE_REQUEST)
                        .message("Duplicate register id in request payload")
                        .errorCode("DUPLICATE_REGISTER_ID")
                        .reviewStatusAfter(null)
                        .idempotent(true)
                        .build());
                continue;
            }

            AttendanceRegister registerFromDB = registerMap.get(registerId);
            if (registerFromDB == null) {
                notFoundCount++;
                results.add(AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.NOT_FOUND)
                        .message("Attendance register not found")
                        .errorCode("REGISTER_NOT_FOUND")
                        .reviewStatusAfter(null)
                        .idempotent(false)
                        .build());
                continue;
            }

            if (StringUtils.isNotBlank(campaignNumber)
                    && !StringUtils.equals(campaignNumber, registerFromDB.getCampaignNumber())) {
                outOfScopeCount++;
                results.add(AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.OUT_OF_SCOPE)
                        .message("Register is outside requested campaign scope")
                        .errorCode("REGISTER_OUT_OF_SCOPE")
                        .reviewStatusBefore(registerFromDB.getReviewStatus())
                        .reviewStatusAfter(registerFromDB.getReviewStatus())
                        .idempotent(false)
                        .build());
                continue;
            }

            if (StringUtils.isNotBlank(localityCode)
                    && !StringUtils.equals(localityCode, registerFromDB.getLocalityCode())) {
                outOfScopeCount++;
                results.add(AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.OUT_OF_SCOPE)
                        .message("Register is outside requested locality scope")
                        .errorCode("REGISTER_OUT_OF_SCOPE")
                        .reviewStatusBefore(registerFromDB.getReviewStatus())
                        .reviewStatusAfter(registerFromDB.getReviewStatus())
                        .idempotent(false)
                        .build());
                continue;
            }

            if (ATTENDANCE_REGISTER_APPROVED.equalsIgnoreCase(registerFromDB.getReviewStatus())) {
                alreadyApprovedCount++;
                results.add(AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.ALREADY_APPROVED)
                        .message("Attendance register is already approved")
                        .errorCode("ALREADY_APPROVED")
                        .reviewStatusBefore(registerFromDB.getReviewStatus())
                        .reviewStatusAfter(ATTENDANCE_REGISTER_APPROVED)
                        .idempotent(true)
                        .build());
                continue;
            }

            AttendanceRegister approvalPayload = buildApprovalPayload(registerFromDB);
            AttendanceRegisterRequest approvalRequest = AttendanceRegisterRequest.builder()
                    .requestInfo(request.getRequestInfo())
                    .attendanceRegister(Collections.singletonList(approvalPayload))
                    .build();

            try {
                attendanceRegisterService.updateAttendanceRegister(approvalRequest);
                approvedCount++;
                results.add(AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.APPROVED)
                        .message("Attendance register approved")
                        .errorCode(null)
                        .reviewStatusBefore(registerFromDB.getReviewStatus())
                        .reviewStatusAfter(ATTENDANCE_REGISTER_APPROVED)
                        .idempotent(false)
                        .build());
            } catch (CustomException customException) {
                AttendanceBulkApprovalResult failureResult = mapExceptionToResult(registerId, registerFromDB, customException);
                results.add(failureResult);

                if (failureResult.getStatus() == AttendanceBulkApprovalStatus.ALREADY_APPROVED) {
                    alreadyApprovedCount++;
                } else if (failureResult.getStatus() == AttendanceBulkApprovalStatus.UNAUTHORIZED) {
                    unauthorizedCount++;
                } else if (failureResult.getStatus() == AttendanceBulkApprovalStatus.NOT_FOUND) {
                    notFoundCount++;
                } else {
                    failedCount++;
                }
            }
        }

        int requestedCount = registerIds.size();
        int uniqueCount = new LinkedHashSet<>(registerIds).size();

        String overallStatus = deriveOverallStatus(approvedCount, alreadyApprovedCount, duplicateCount, invalidIdCount,
                notFoundCount, outOfScopeCount, unauthorizedCount, failedCount);

        return AttendanceBulkApprovalSummary.builder()
                .tenantId(tenantId)
                .campaignNumber(campaignNumber)
                .localityCode(localityCode)
                .actor(request.getRequestInfo().getUserInfo().getUuid())
                .processedAt(System.currentTimeMillis())
                .status(overallStatus)
                .requestedCount(requestedCount)
                .uniqueCount(uniqueCount)
                .approvedCount(approvedCount)
                .alreadyApprovedCount(alreadyApprovedCount)
                .duplicateCount(duplicateCount)
                .invalidIdCount(invalidIdCount)
                .notFoundCount(notFoundCount)
                .outOfScopeCount(outOfScopeCount)
                .unauthorizedCount(unauthorizedCount)
                .failedCount(failedCount)
                .results(results)
                .build();
    }

    private AttendanceBulkApprovalResult mapExceptionToResult(String registerId, AttendanceRegister registerFromDB, CustomException exception) {
        String errorCode = exception.getCode();

        if ("ATTENDANCE_REGISTER_REVIEW_STATUS_APPROVED".equals(errorCode)) {
            return AttendanceBulkApprovalResult.builder()
                    .registerId(registerId)
                    .status(AttendanceBulkApprovalStatus.ALREADY_APPROVED)
                    .message("Attendance register is already approved")
                    .errorCode(errorCode)
                    .reviewStatusBefore(registerFromDB.getReviewStatus())
                    .reviewStatusAfter(ATTENDANCE_REGISTER_APPROVED)
                    .idempotent(true)
                    .build();
        }

        if ("INVALID_REGISTER_MODIFY".equals(errorCode)) {
            String message = exception.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains("does not exists")) {
                return AttendanceBulkApprovalResult.builder()
                        .registerId(registerId)
                        .status(AttendanceBulkApprovalStatus.NOT_FOUND)
                        .message("Attendance register not found")
                        .errorCode(errorCode)
                        .reviewStatusBefore(registerFromDB.getReviewStatus())
                        .reviewStatusAfter(registerFromDB.getReviewStatus())
                        .idempotent(false)
                        .build();
            }

            return AttendanceBulkApprovalResult.builder()
                    .registerId(registerId)
                    .status(AttendanceBulkApprovalStatus.UNAUTHORIZED)
                    .message("User does not have permission to approve this register")
                    .errorCode(errorCode)
                    .reviewStatusBefore(registerFromDB.getReviewStatus())
                    .reviewStatusAfter(registerFromDB.getReviewStatus())
                    .idempotent(false)
                    .build();
        }

        return AttendanceBulkApprovalResult.builder()
                .registerId(registerId)
                .status(AttendanceBulkApprovalStatus.FAILED)
                .message(exception.getMessage())
                .errorCode(errorCode)
                .reviewStatusBefore(registerFromDB.getReviewStatus())
                .reviewStatusAfter(registerFromDB.getReviewStatus())
                .idempotent(false)
                .build();
    }

    private String deriveOverallStatus(int approvedCount,
                                       int alreadyApprovedCount,
                                       int duplicateCount,
                                       int invalidIdCount,
                                       int notFoundCount,
                                       int outOfScopeCount,
                                       int unauthorizedCount,
                                       int failedCount) {
        int successCount = approvedCount + alreadyApprovedCount;
        int failureLikeCount = duplicateCount + invalidIdCount + notFoundCount + outOfScopeCount + unauthorizedCount + failedCount;

        if (successCount == 0) {
            return "FAILED";
        }
        if (failureLikeCount > 0) {
            return "PARTIAL_SUCCESS";
        }
        return "SUCCESS";
    }

    private AttendanceRegister buildApprovalPayload(AttendanceRegister registerFromDB) {
        return AttendanceRegister.builder()
                .id(registerFromDB.getId())
                .tenantId(registerFromDB.getTenantId())
                .registerNumber(registerFromDB.getRegisterNumber())
                .name(registerFromDB.getName())
                .referenceId(registerFromDB.getReferenceId())
                .serviceCode(registerFromDB.getServiceCode())
                .startDate(registerFromDB.getStartDate())
                .endDate(registerFromDB.getEndDate())
                .status(registerFromDB.getStatus())
                .staff(registerFromDB.getStaff())
                .attendees(registerFromDB.getAttendees())
                .auditDetails(registerFromDB.getAuditDetails())
                .additionalDetails(registerFromDB.getAdditionalDetails())
                .localityCode(registerFromDB.getLocalityCode())
                .campaignNumber(registerFromDB.getCampaignNumber())
                .isDeleted(registerFromDB.getIsDeleted())
                .reviewStatus(ATTENDANCE_REGISTER_APPROVED)
                .registerPeriodStatus(registerFromDB.getRegisterPeriodStatus())
                .periodStatuses(registerFromDB.getPeriodStatuses())
                .build();
    }

    private void validateRole(AttendanceBulkApprovalRequest request) {
        Set<String> userRoles = HRMSUtil.getUserRoleCodes(request.getRequestInfo());
        Set<String> allowedRoles = HRMSUtil.getRegisterOpenSearchEnabledRoles(
                attendanceServiceConfiguration.getAttendanceBulkApprovalAllowedRoles());

        if (CollectionUtils.isEmpty(allowedRoles) || Collections.disjoint(userRoles, allowedRoles)) {
            throw new CustomException("UNAUTHORIZED_ROLE",
                    "User does not have permission to bulk approve attendance. Allowed roles: " + allowedRoles);
        }
    }

    private void validateRequest(AttendanceBulkApprovalRequest request) {
        if (request == null || request.getRequestInfo() == null || request.getRequestInfo().getUserInfo() == null
                || StringUtils.isBlank(request.getRequestInfo().getUserInfo().getUuid())) {
            throw new CustomException("REQUEST_INFO", "RequestInfo with valid user is mandatory");
        }

        if (request.getBulkApproval() == null) {
            throw new CustomException("BULK_APPROVAL_REQUEST", "bulkApproval object is mandatory");
        }

        if (StringUtils.isBlank(request.getBulkApproval().getTenantId())) {
            throw new CustomException("TENANT_ID", "Tenant is mandatory");
        }

        List<String> registerIds = request.getBulkApproval().getRegisterIds();
        if (CollectionUtils.isEmpty(registerIds)) {
            throw new CustomException("EMPTY_REGISTER_IDS", "At least one registerId is required");
        }

        Integer maxBatchSize = attendanceServiceConfiguration.getAttendanceBulkApprovalMaxBatchSize();
        if (maxBatchSize != null && registerIds.size() > maxBatchSize) {
            throw new CustomException("BATCH_SIZE_EXCEEDED",
                    "Maximum allowed registerIds in single bulk approval request is " + maxBatchSize);
        }
    }
}
