package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.common.response.PageResult;
import com.chengming.med.dto.personal.CancelAccountRequest;
import com.chengming.med.dto.personal.FavoriteRequest;
import com.chengming.med.dto.personal.FavoriteView;
import com.chengming.med.dto.personal.NotificationView;
import com.chengming.med.dto.personal.PersonalSummary;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.PersonalCenterService;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/patient/center")
@RequirePermission("profile.self.manage")
public class PersonalCenterController {

    private final PersonalCenterService service;

    public PersonalCenterController(PersonalCenterService service) {
        this.service = service;
    }

    @GetMapping("/favorites")
    public ApiResponse<List<FavoriteView>> favorites(@RequestParam(required = false) String targetType) {
        return ApiResponse.ok(service.favorites(targetType));
    }

    @PostMapping("/favorites")
    public ApiResponse<FavoriteView> addFavorite(@RequestBody FavoriteRequest request) {
        return ApiResponse.ok(service.addFavorite(request));
    }

    @DeleteMapping("/favorites/{id}")
    public ApiResponse<Void> removeFavorite(@PathVariable long id) {
        service.removeFavorite(id);
        return ApiResponse.ok();
    }

    @GetMapping("/notifications")
    public ApiResponse<PageResult<NotificationView>> notifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.notifications(unreadOnly, page, pageSize));
    }

    @PostMapping("/notifications/{id}/read")
    public ApiResponse<Void> markRead(@PathVariable long id) {
        service.markRead(id);
        return ApiResponse.ok();
    }

    @PostMapping("/notifications/read-all")
    public ApiResponse<Void> markAllRead() {
        service.markAllRead();
        return ApiResponse.ok();
    }

    @GetMapping("/summary")
    public ApiResponse<PersonalSummary> summary() {
        return ApiResponse.ok(service.summary());
    }

    @PostMapping("/account/cancel")
    public ApiResponse<Void> cancel(@RequestBody CancelAccountRequest request) {
        service.cancelAccount(request);
        return ApiResponse.ok();
    }
}
