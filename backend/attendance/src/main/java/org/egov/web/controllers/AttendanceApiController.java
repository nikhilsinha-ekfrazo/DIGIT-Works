package org.egov.web.controllers;


import com.fasterxml.jackson.databind.ObjectMapper;
import digit.models.coremodels.RequestInfoWrapper;
import io.swagger.annotations.ApiParam;
import jakarta.servlet.http.HttpServletRequest;
import org.egov.common.contract.response.ResponseInfo;
import org.egov.service.AttendanceBulkApprovalService;
import org.egov.service.AttendanceRegisterService;
import org.egov.util.ResponseInfoFactory;
import org.egov.web.models.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;


@Controller
@RequestMapping("/v1")
public class AttendanceApiController {

    private final ObjectMapper objectMapper;

    private final HttpServletRequest request;

    private final ResponseInfoFactory responseInfoCreator;

    private final AttendanceRegisterService attendanceRegisterService;
    private final AttendanceBulkApprovalService attendanceBulkApprovalService;
    private final ResponseInfoFactory responseInfoFactory;

    @Autowired
    public AttendanceApiController(ObjectMapper objectMapper,
                                   HttpServletRequest request,
                                   ResponseInfoFactory responseInfoCreator,
                                   AttendanceRegisterService attendanceRegisterService,
                                   ResponseInfoFactory responseInfoFactory,
                                   AttendanceBulkApprovalService attendanceBulkApprovalService) {
        this.objectMapper = objectMapper;
        this.request = request;
        this.responseInfoCreator = responseInfoCreator;
        this.attendanceRegisterService = attendanceRegisterService;
        this.responseInfoFactory = responseInfoFactory;
        this.attendanceBulkApprovalService = attendanceBulkApprovalService;
    }

    @RequestMapping(value = "/_create", method = RequestMethod.POST)
    public ResponseEntity<AttendanceRegisterResponse> createAttendanceRegister(@ApiParam(value = "", allowableValues = "application/json") @RequestHeader(value = "Content-Type", required = false) String contentType, @ApiParam(value = "") @Valid @RequestBody AttendanceRegisterRequest attendanceRegisterRequest) {
        AttendanceRegisterRequest enrichedAttendanceRegisterRequest = attendanceRegisterService.createAttendanceRegister(attendanceRegisterRequest);

        ResponseInfo responseInfo = responseInfoFactory.createResponseInfoFromRequestInfo(attendanceRegisterRequest.getRequestInfo(), true);
        AttendanceRegisterResponse attendanceRegisterResponse = AttendanceRegisterResponse.builder().responseInfo(responseInfo).attendanceRegister(enrichedAttendanceRegisterRequest.getAttendanceRegister()).build();
        return new ResponseEntity<AttendanceRegisterResponse>(attendanceRegisterResponse, HttpStatus.OK);
    }

    @RequestMapping(value = "/_search", method = RequestMethod.POST)
    public ResponseEntity<AttendanceRegisterResponse> searchAttendanceRegister(@Valid @ModelAttribute AttendanceRegisterSearchCriteria searchCriteria, @Valid @RequestBody RequestInfoWrapper requestInfoWrapper) {
        AttendanceRegisterResponse attendanceRegisterResponse = attendanceRegisterService.searchAttendanceRegister(requestInfoWrapper, searchCriteria);
        ResponseInfo responseInfo = responseInfoCreator.createResponseInfoFromRequestInfo(requestInfoWrapper.getRequestInfo(), true);
        attendanceRegisterResponse.setResponseInfo(responseInfo);
        return new ResponseEntity<AttendanceRegisterResponse>(attendanceRegisterResponse, HttpStatus.OK);
    }

    @RequestMapping(value = "/_update", method = RequestMethod.POST)
    public ResponseEntity<AttendanceRegisterResponse> updateAttendanceRegister(@ApiParam(value = "", allowableValues = "application/json") @RequestHeader(value = "Content-Type", required = false) String contentType, @ApiParam(value = "") @Valid @RequestBody AttendanceRegisterRequest attendanceRegisterRequest) {
        AttendanceRegisterRequest enrichedAttendanceRegisterRequest = attendanceRegisterService.updateAttendanceRegister(attendanceRegisterRequest);

        ResponseInfo responseInfo = responseInfoFactory.createResponseInfoFromRequestInfo(attendanceRegisterRequest.getRequestInfo(), true);
        AttendanceRegisterResponse attendanceRegisterResponse = AttendanceRegisterResponse.builder().responseInfo(responseInfo).attendanceRegister(enrichedAttendanceRegisterRequest.getAttendanceRegister()).build();
        return new ResponseEntity<AttendanceRegisterResponse>(attendanceRegisterResponse, HttpStatus.OK);
    }

    @RequestMapping(value = "/bulk/_approve", method = RequestMethod.POST)
    public ResponseEntity<AttendanceBulkApprovalResponse> bulkApproveAttendanceRegisters(@ApiParam(value = "", allowableValues = "application/json") @RequestHeader(value = "Content-Type", required = false) String contentType, @ApiParam(value = "") @Valid @RequestBody AttendanceBulkApprovalRequest bulkApprovalRequest) {
        AttendanceBulkApprovalSummary summary = attendanceBulkApprovalService.bulkApproveAttendanceRegisters(bulkApprovalRequest);
        ResponseInfo responseInfo = responseInfoFactory.createResponseInfoFromRequestInfo(bulkApprovalRequest.getRequestInfo(), true);
        AttendanceBulkApprovalResponse response = AttendanceBulkApprovalResponse.builder()
                .responseInfo(responseInfo)
                .bulkApproval(summary)
                .build();
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @RequestMapping(value = "/_delete", method = RequestMethod.POST)
    public ResponseEntity<AttendanceRegisterDeleteResponse> deleteAttendanceRegister(@Valid @RequestBody AttendanceRegisterDeleteRequest request) {
        AttendanceRegisterDeleteRequest result = attendanceRegisterService.deleteAttendanceRegister(request);
        ResponseInfo responseInfo = responseInfoFactory.createResponseInfoFromRequestInfo(request.getRequestInfo(), true);
        AttendanceRegisterDeleteResponse response = AttendanceRegisterDeleteResponse.builder()
                .responseInfo(responseInfo)
                .attendanceRegister(result.getAttendanceRegister())
                .build();
        return new ResponseEntity<>(response, HttpStatus.OK);
    }


}
