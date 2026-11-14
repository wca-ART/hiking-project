package com.hiking.rt.controller;

import com.hiking.common.ApiResult;
import com.hiking.rt.dto.ImportRequest;
import com.hiking.rt.service.ImportService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** R7 管理端批量导入：GeoJSON / GPX，逐条返回错误。 */
@RestController
@RequestMapping("/api/v1/admin/import")
public class ImportController {

    private final ImportService importService;

    public ImportController(ImportService importService) {
        this.importService = importService;
    }

    /** body: {"content": "...", "routeId": 4, "defaultType": "OTHER", "defaultLevel": "MEDIUM"} */
    @PostMapping("/risk-points")
    public ApiResult<ImportService.ImportResult> riskPoints(
            @RequestBody ImportRequest request,
            @RequestParam(required = false) Long routeId,
            @RequestParam(required = false) String defaultType,
            @RequestParam(required = false) String defaultLevel) {
        Long targetRoute = request.getRouteId() != null ? request.getRouteId() : routeId;
        String type = request.getDefaultType() != null ? request.getDefaultType() : defaultType;
        String level = request.getDefaultLevel() != null ? request.getDefaultLevel() : defaultLevel;
        return ApiResult.ok(importService.importRiskPoints(request.getContent(), targetRoute, type, level));
    }

    /** body: {"content": "...", "name": "路线名", "difficulty": "HIGH", "description": "..."} */
    @PostMapping("/routes")
    public ApiResult<ImportService.ImportResult> routes(
            @RequestBody ImportRequest request,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String description) {
        String finalName = request.getName() != null ? request.getName() : name;
        String finalDifficulty = request.getDifficulty() != null ? request.getDifficulty() : difficulty;
        String finalDescription = request.getDescription() != null ? request.getDescription() : description;
        return ApiResult.ok(importService.importRoute(request.getContent(), finalName, finalDifficulty, finalDescription));
    }
}
