package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.dto.*;
import com.guizhou.survey.auth.api.vo.AccountAllocationVO;
import com.guizhou.survey.auth.service.AccountAllocationService;
import com.guizhou.survey.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 分配结果与短期凭据文件严格分离。@author survey @since 2026-11-10 */
@RestController
@RequestMapping("/api/user/admin/allocation")
@RequiredArgsConstructor
public class AccountAllocationController {
    private final AccountAllocationService service;
    @PostMapping("/preview")
    public Result<List<AccountAllocationVO.Item>> preview(@Valid @RequestBody AccountAllocationRequestDTO dto) {
        return Result.ok(service.preview(dto));
    }
    @PostMapping
    public Result<AccountAllocationVO> allocate(@Valid @RequestBody AccountAllocationRequestDTO dto) throws Exception {
        return Result.ok(service.allocate(dto));
    }
    @GetMapping
    public Result<List<AccountAllocationVO>> history() { return Result.ok(service.history()); }
    @PostMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable("id") Long id,
            @Valid @RequestBody CredentialDownloadRequestDTO dto) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=initial-credentials.csv")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(service.download(id, dto.getPassword()));
    }
}
