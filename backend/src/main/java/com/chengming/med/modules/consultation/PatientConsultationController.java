package com.chengming.med.modules.consultation;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.consultation.dto.AnalysisView;
import com.chengming.med.modules.consultation.dto.ConsultationDetail;
import com.chengming.med.modules.consultation.dto.ConsultationView;
import com.chengming.med.modules.consultation.dto.CreateConsultationRequest;
import com.chengming.med.modules.consultation.dto.SendMessageRequest;
import com.chengming.med.modules.consultation.dto.SendMessageResponse;
import com.chengming.med.modules.consultation.dto.SubmitConsultationRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/patient/consultations")
@RequirePermission("consultation.use")
public class PatientConsultationController {

    private final ConsultationService service;

    public PatientConsultationController(ConsultationService service) {
        this.service = service;
    }

    @PostMapping
    public ApiResponse<ConsultationDetail> create(@RequestBody CreateConsultationRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PostMapping("/{id}/messages")
    public ApiResponse<SendMessageResponse> sendMessage(@PathVariable long id,
                                                        @RequestBody SendMessageRequest request) {
        return ApiResponse.ok(service.sendMessage(id, request.content()));
    }

    @PostMapping("/{id}/analyze")
    public ApiResponse<AnalysisView> analyze(@PathVariable long id) {
        return ApiResponse.ok(service.analyze(id));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<ConsultationDetail> submit(@PathVariable long id,
                                                  @RequestBody(required = false) SubmitConsultationRequest request) {
        return ApiResponse.ok(service.submit(id, request));
    }

    @PostMapping("/{id}/withdraw")
    public ApiResponse<ConsultationDetail> withdraw(@PathVariable long id) {
        return ApiResponse.ok(service.withdraw(id));
    }

    @GetMapping
    public ApiResponse<PageResult<ConsultationView>> list(@RequestParam(required = false) String status,
                                                          @RequestParam(defaultValue = "1") int page,
                                                          @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(service.listMine(status, page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<ConsultationDetail> detail(@PathVariable long id) {
        return ApiResponse.ok(service.getMine(id));
    }
}
