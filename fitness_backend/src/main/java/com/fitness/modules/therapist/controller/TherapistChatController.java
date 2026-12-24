package com.fitness.modules.therapist.controller;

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
 * 康复师端在线沟通接口
 */
@RestController
@RequestMapping("/api/therapist/chat")
@RequiredArgsConstructor
public class TherapistChatController {

    private final ChatService chatService;
    private final JwtUtil jwtUtil;

    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> sessions() {
        return Result.ok(chatService.sessions(jwtUtil.getCurrentUserId(), "therapist"));
    }

    @GetMapping("/unread")
    public Result<Map<String, Object>> unread() {
        return Result.ok(chatService.unreadCount(jwtUtil.getCurrentUserId(), "therapist"));
    }

    @GetMapping("/sessions/{requestId}/messages")
    public Result<Map<String, Object>> messages(@PathVariable Long requestId) {
        return Result.ok(chatService.messages(jwtUtil.getCurrentUserId(), "therapist", requestId));
    }

    @PostMapping("/sessions/{requestId}/messages")
    public Result<Map<String, Object>> send(@PathVariable Long requestId,
                                            @Valid @RequestBody MessageRequest request) {
        return Result.ok(chatService.send(jwtUtil.getCurrentUserId(), "therapist", requestId, request.getContent()));
    }
}
