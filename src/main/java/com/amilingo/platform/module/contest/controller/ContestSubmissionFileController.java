package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionFileView;
import com.amilingo.platform.module.contest.service.ContestSubmissionFileService;
import com.amilingo.platform.module.contest.service.ContestSubmissionFileService.FileDownload;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** 竞赛作品附件接口。 */
@RestController
@RequestMapping("/api/v1/contest")
public class ContestSubmissionFileController {

    private final ContestSubmissionFileService fileService;

    public ContestSubmissionFileController(ContestSubmissionFileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping(value = "/submissions/{id}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<SubmissionFileView> upload(@PathVariable("id") Long submissionId,
                                                  @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok("File uploaded",
                fileService.upload(SecurityUtil.getCurrentUserId(), submissionId, file));
    }

    @GetMapping("/submissions/{id}/files")
    public ApiResponse<List<SubmissionFileView>> list(@PathVariable("id") Long submissionId) {
        return ApiResponse.ok(fileService.list(SecurityUtil.getCurrentUserId(), submissionId));
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<Resource> download(@PathVariable("id") Long fileId) {
        FileDownload download = fileService.download(SecurityUtil.getCurrentUserId(), fileId);
        String encoded = URLEncoder.encode(download.fileName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        MediaType mediaType = download.contentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(download.contentType());
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename*=UTF-8''" + encoded)
                .body(download.resource());
    }

    @DeleteMapping("/files/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") Long fileId) {
        fileService.delete(SecurityUtil.getCurrentUserId(), fileId);
        return ApiResponse.ok("File deleted", null);
    }
}