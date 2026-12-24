package com.fitness.modules.patient.controller;

import com.fitness.common.Result;
import com.fitness.modules.chat.dto.MessageRequest;
import com.fitness.modules.chat.service.ChatService;
import com.fitness.security.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 患者端在线沟通接口
 */
@RestController
@RequestMapping("/api/patient/chat")
@RequiredArgsConstructor
public class PatientChatController {

    private final ChatService chatService;
    private final JwtUtil jwtUtil;

    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> sessions() {
        return Result.ok(chatService.sessions(jwtUtil.getCurrentUserId(), "patient"));
    }

    @GetMapping("/unread")
    public Result<Map<String, Object>> unread() {
        return Result.ok(chatService.unreadCount(jwtUtil.getCurrentUserId(), "patient"));
    }

    @GetMapping("/sessions/{requestId}/messages")
    public Result<Map<String, Object>> messages(@PathVariable Long requestId) {
        return Result.ok(chatService.messages(jwtUtil.getCurrentUserId(), "patient", requestId));
    }

    @PostMapping("/sessions/{requestId}/messages")
    public Result<Map<String, Object>> send(@PathVariable Long requestId,
                                            @Valid @RequestBody MessageRequest request) {
        return Result.ok(chatService.send(jwtUtil.getCurrentUserId(), "patient", requestId, request.getContent()));
    }
}
