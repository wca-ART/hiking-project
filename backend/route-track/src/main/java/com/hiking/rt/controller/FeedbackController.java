package com.hiking.rt.controller;

import com.hiking.afw.security.CurrentUser;
import com.hiking.common.ApiResult;
import com.hiking.common.Constants;
import com.hiking.common.PageResult;
import com.hiking.rt.dto.FeedbackRequest;
import com.hiking.rt.dto.FeedbackReviewRequest;
import com.hiking.rt.service.FeedbackService;
import com.hiking.rt.vo.FeedbackVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** R9 出行者上报风险点 + R10 管理端审核（合并/驳回）。 */
@RestController
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping("/api/v1/app/feedback")
    public ApiResult<FeedbackVO> submit(@RequestBody FeedbackRequest request) {
        return ApiResult.ok(feedbackService.submit(CurrentUser.id(), request));
    }

    @GetMapping("/api/v1/app/feedback")
    public ApiResult<List<FeedbackVO>> mine() {
        return ApiResult.ok(feedbackService.mine(CurrentUser.id()));
    }

    @GetMapping("/api/v1/admin/feedback")
    public ApiResult<PageResult<FeedbackVO>> adminList(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(feedbackService.adminList(status, page, Math.min(size, Constants.PAGE_MAX_SIZE)));
    }

    @PostMapping("/api/v1/admin/feedback/{id}/review")
    public ApiResult<FeedbackVO> review(@PathVariable Long id, @RequestBody FeedbackReviewRequest request) {
        return ApiResult.ok(feedbackService.review(CurrentUser.id(), id, request));
    }
}
