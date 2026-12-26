package com.fitness.modules.therapist.controller;

import com.fitness.common.FileStorage;
import com.fitness.modules.therapist.service.TherapistCredentialService;
import com.fitness.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 康复师证件文件读取（需登录；仅管理员与证件所属康复师本人可访问）
 */
@RestController
@RequestMapping("/api/credentials")
@RequiredArgsConstructor
public class CredentialFileController {

    private final TherapistCredentialService credentialService;
    private final JwtUtil jwtUtil;

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long id) {
        FileStorage.FileData data = credentialService.loadFile(id, jwtUtil.getCurrentUserId(), jwtUtil.getCurrentRole());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(data.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"credential-" + id + "." + data.ext() + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(data.bytes());
    }
}
