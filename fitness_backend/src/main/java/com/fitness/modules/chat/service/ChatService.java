package com.fitness.modules.chat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.ChatMessage;
import com.fitness.entity.ChatSession;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.ChatMessageMapper;
import com.fitness.mapper.ChatSessionMapper;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 在线沟通业务：会话列表、历史消息、发送消息。
 * 规则：仅受理后生成会话并可发送；服务完成后会话只读；双方只能访问自己的会话。
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final HelpRequestMapper helpRequestMapper;
    private final PatientMapper patientMapper;
    private final TherapistMapper therapistMapper;
    private final UserMapper userMapper;

    public List<Map<String, Object>> sessions(Long userId, String role) {
        List<ChatSession> sessions;
        if ("patient".equals(role)) {
            Patient patient = requirePatient(userId);
            sessions = chatSessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                    .eq(ChatSession::getPatientId, patient.getId())
                    .orderByDesc(ChatSession::getCreatedAt));
        } else {
            Therapist therapist = requireTherapist(userId);
            sessions = chatSessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                    .eq(ChatSession::getTherapistId, therapist.getId())
                    .orderByDesc(ChatSession::getCreatedAt));
        }
        List<Map<String, Object>> result = new ArrayList<>();
        if (sessions != null) {
            for (ChatSession s : sessions) {
                result.add(sessionMap(s, role));
            }
        }
        // 会话按最后消息时间倒序（无消息时按会话创建时间），同一时间按会话ID倒序
        result.sort((a, b) -> {
            LocalDateTime ta = a.get("lastTime") instanceof LocalDateTime ? (LocalDateTime) a.get("lastTime") : null;
            LocalDateTime tb = b.get("lastTime") instanceof LocalDateTime ? (LocalDateTime) b.get("lastTime") : null;
            if (ta != null && tb != null) {
                int c = tb.compareTo(ta);
                if (c != 0) {
                    return c;
                }
            } else if (ta != null) {
                return -1;
            } else if (tb != null) {
                return 1;
            }
            Long ia = a.get("id") instanceof Number ? ((Number) a.get("id")).longValue() : 0L;
            Long ib = b.get("id") instanceof Number ? ((Number) b.get("id")).longValue() : 0L;
            return Long.compare(ib, ia);
        });
        return result;
    }

    /** 当前用户未读消息总数（用于患者端/康复师端菜单、首页入口角标） */
    public Map<String, Object> unreadCount(Long userId, String role) {
        List<ChatSession> sessions;
        if ("patient".equals(role)) {
            Patient patient = requirePatient(userId);
            sessions = chatSessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                    .eq(ChatSession::getPatientId, patient.getId()));
        } else {
            Therapist therapist = requireTherapist(userId);
            sessions = chatSessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                    .eq(ChatSession::getTherapistId, therapist.getId()));
        }
        long total = 0L;
        List<Map<String, Object>> items = new ArrayList<>();
        if (sessions != null) {
            for (ChatSession s : sessions) {
                long count = unreadOf(s, role);
                total += count;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("requestId", s.getRequestId());
                item.put("unreadCount", count);
                items.add(item);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("unreadCount", total);
        result.put("sessions", items);
        return result;
    }

    public Map<String, Object> messages(Long userId, String role, Long requestId) {
        ChatSession session = requireSession(userId, role, requestId);
        // 将对方发来的消息标记为已读
        String peerRole = "patient".equals(role) ? "therapist" : "patient";
        chatMessageMapper.update(null, new LambdaUpdateWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, session.getId())
                .eq(ChatMessage::getSenderRole, peerRole)
                .eq(ChatMessage::getIsRead, 0)
                .set(ChatMessage::getIsRead, 1));

        List<ChatMessage> messages = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, session.getId())
                .orderByAsc(ChatMessage::getCreatedAt)
                .orderByAsc(ChatMessage::getId));
        Map<Long, String> nameCache = new LinkedHashMap<>();
        List<Map<String, Object>> items = new ArrayList<>();
        for (ChatMessage m : messages) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId());
            item.put("senderRole", m.getSenderRole());
            item.put("senderName", nameCache.computeIfAbsent(m.getSenderId(), id -> {
                User u = userMapper.selectById(id);
                return u == null ? "未知用户" : u.getRealName();
            }));
            item.put("content", m.getContent());
            item.put("msgType", m.getMsgType());
            item.put("createdAt", m.getCreatedAt());
            items.add(item);
        }
        HelpRequest request = helpRequestMapper.selectById(session.getRequestId());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessionId", session.getId());
        result.put("requestId", session.getRequestId());
        result.put("status", session.getStatus());
        result.put("readOnly", "read_only".equals(session.getStatus()));
        result.put("requestStatus", request == null ? null : request.getStatus());
        result.put("requestStatusText", request == null ? "" : com.fitness.common.BizConstants.statusText(request.getStatus()));
        result.put("canSend", "active".equals(session.getStatus())
                && request != null && "serving".equals(request.getStatus()));
        result.put("peerName", peerName(session, role));
        result.put("messages", items);
        return result;
    }

    public Map<String, Object> send(Long userId, String role, Long requestId, String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "消息内容不能为空");
        }
        String text = content.trim();
        if (text.length() > 1000) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "消息内容不能超过1000字");
        }
        ChatSession session = requireSession(userId, role, requestId);
        if (!"active".equals(session.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "服务已完成，当前会话为只读，无法发送消息");
        }
        HelpRequest request = helpRequestMapper.selectById(session.getRequestId());
        if (request == null || !"serving".equals(request.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "当前申请不在服务中，无法发送消息");
        }
        ChatMessage message = new ChatMessage();
        message.setSessionId(session.getId());
        message.setSenderId(userId);
        message.setSenderRole(role);
        message.setContent(text);
        message.setMsgType("text");
        message.setIsRead(0);
        chatMessageMapper.insert(message);

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", message.getId());
        item.put("senderRole", role);
        User user = userMapper.selectById(userId);
        item.put("senderName", user == null ? "" : user.getRealName());
        item.put("content", text);
        item.put("msgType", "text");
        item.put("createdAt", message.getCreatedAt() == null ? LocalDateTime.now() : message.getCreatedAt());
        return item;
    }

    private ChatSession requireSession(Long userId, String role, Long requestId) {
        ChatSession session = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getRequestId, requestId));
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "会话不存在，康复师受理申请后才会开启沟通");
        }
        if ("patient".equals(role)) {
            Patient patient = requirePatient(userId);
            if (!session.getPatientId().equals(patient.getId())) {
                throw new BusinessException(ResultCode.FORBIDDEN);
            }
        } else {
            Therapist therapist = requireTherapist(userId);
            if (!session.getTherapistId().equals(therapist.getId())) {
                throw new BusinessException(ResultCode.FORBIDDEN);
            }
        }
        return session;
    }

    private Map<String, Object> sessionMap(ChatSession s, String role) {
        HelpRequest request = helpRequestMapper.selectById(s.getRequestId());
        List<ChatMessage> last = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, s.getId())
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT 1"));
        ChatMessage lastMsg = last.isEmpty() ? null : last.get(0);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("requestId", s.getRequestId());
        m.put("status", s.getStatus());
        m.put("readOnly", "read_only".equals(s.getStatus()));
        m.put("requestStatus", request == null ? null : request.getStatus());
        m.put("requestStatusText", request == null ? "" : com.fitness.common.BizConstants.statusText(request.getStatus()));
        m.put("peerName", peerName(s, role));
        m.put("lastMessage", lastMsg == null ? "" : lastMsg.getContent());
        m.put("lastTime", lastMsg == null ? s.getCreatedAt() : lastMsg.getCreatedAt());
        m.put("unreadCount", unreadOf(s, role));
        m.put("createdAt", s.getCreatedAt());
        m.put("closedAt", s.getClosedAt());
        return m;
    }

    private long unreadOf(ChatSession s, String role) {
        Long count = chatMessageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, s.getId())
                .ne(ChatMessage::getSenderRole, role)
                .eq(ChatMessage::getIsRead, 0));
        return count == null ? 0L : count;
    }

    private String peerName(ChatSession s, String role) {
        if ("patient".equals(role)) {
            Therapist t = therapistMapper.selectById(s.getTherapistId());
            User u = t == null ? null : userMapper.selectById(t.getUserId());
            return u == null ? "康复师" : u.getRealName();
        } else {
            Patient p = patientMapper.selectById(s.getPatientId());
            User u = p == null ? null : userMapper.selectById(p.getUserId());
            return u == null ? "患者" : u.getRealName();
        }
    }

    private Patient requirePatient(Long userId) {
        Patient p = patientMapper.selectOne(new LambdaQueryWrapper<Patient>().eq(Patient::getUserId, userId));
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "患者档案不存在");
        }
        return p;
    }

    private Therapist requireTherapist(Long userId) {
        Therapist t = therapistMapper.selectOne(new LambdaQueryWrapper<Therapist>().eq(Therapist::getUserId, userId));
        if (t == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师档案不存在");
        }
        return t;
    }
}
