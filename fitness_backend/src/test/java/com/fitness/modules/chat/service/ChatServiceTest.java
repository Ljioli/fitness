package com.fitness.modules.chat.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.Authorization;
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
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块6专项：聊天未读数、会话按最后消息排序、读取标记已读、完成后只读、非关联角色越权拒绝。
 */
@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock private ChatSessionMapper chatSessionMapper;
    @Mock private ChatMessageMapper chatMessageMapper;
    @Mock private HelpRequestMapper helpRequestMapper;
    @Mock private PatientMapper patientMapper;
    @Mock private TherapistMapper therapistMapper;
    @Mock private UserMapper userMapper;

    @InjectMocks private ChatService chatService;

    @BeforeAll
    static void initLambdaCache() {
        for (Class<?> entity : List.of(ChatMessage.class, ChatSession.class, HelpRequest.class, Authorization.class)) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), entity.getSimpleName()), entity);
        }
    }

    @BeforeEach
    void setUp() {
        Patient patient = new Patient();
        patient.setId(5L);
        patient.setUserId(2L);
        Therapist therapist = new Therapist();
        therapist.setId(9L);
        therapist.setUserId(3L);
        User patientUser = new User();
        patientUser.setId(2L);
        patientUser.setRealName("张小明");
        User therapistUser = new User();
        therapistUser.setId(3L);
        therapistUser.setRealName("李康复");
        lenient().when(patientMapper.selectOne(any())).thenReturn(patient);
        lenient().when(therapistMapper.selectOne(any())).thenReturn(therapist);
        lenient().when(patientMapper.selectById(5L)).thenReturn(patient);
        lenient().when(therapistMapper.selectById(9L)).thenReturn(therapist);
        lenient().when(userMapper.selectById(2L)).thenReturn(patientUser);
        lenient().when(userMapper.selectById(3L)).thenReturn(therapistUser);
    }

    private ChatSession session(long id, long requestId, String status, LocalDateTime createdAt, LocalDateTime closedAt) {
        ChatSession s = new ChatSession();
        s.setId(id);
        s.setRequestId(requestId);
        s.setPatientId(5L);
        s.setTherapistId(9L);
        s.setStatus(status);
        s.setCreatedAt(createdAt);
        s.setClosedAt(closedAt);
        return s;
    }

    private ChatMessage message(long id, long sessionId, long senderId, String senderRole,
                                String content, LocalDateTime createdAt, int isRead) {
        ChatMessage m = new ChatMessage();
        m.setId(id);
        m.setSessionId(sessionId);
        m.setSenderId(senderId);
        m.setSenderRole(senderRole);
        m.setContent(content);
        m.setMsgType("text");
        m.setIsRead(isRead);
        m.setCreatedAt(createdAt);
        return m;
    }

    private HelpRequest request(long id, String status) {
        HelpRequest r = new HelpRequest();
        r.setId(id);
        r.setPatientId(5L);
        r.setTherapistId(9L);
        r.setStatus(status);
        return r;
    }

    @Test
    void sessionsSortedByLastMessageAndReturnUnreadCount() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession s1 = session(1L, 31L, "active", now.minusDays(10), null);
        ChatSession s2 = session(2L, 32L, "active", now.minusDays(5), null);
        ChatSession s3 = session(3L, 33L, "read_only", now.minusDays(1), now.minusHours(1));
        when(chatSessionMapper.selectList(any())).thenReturn(List.of(s1, s2, s3));
        when(helpRequestMapper.selectById(any())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            return request(id, id == 33L ? "completed" : "serving");
        });
        when(chatMessageMapper.selectList(any())).thenReturn(
                List.of(message(101L, 1L, 3L, "therapist", "稍等一下", now.minusHours(1), 0)),
                List.of(message(102L, 2L, 2L, "patient", "好的谢谢", now.minusHours(2), 0)),
                List.of());
        when(chatMessageMapper.selectCount(any())).thenReturn(2L, 0L, 1L);

        List<Map<String, Object>> sessions = chatService.sessions(2L, "patient");

        assertEquals(3, sessions.size());
        assertEquals(31L, sessions.get(0).get("requestId"));
        assertEquals(32L, sessions.get(1).get("requestId"));
        assertEquals(33L, sessions.get(2).get("requestId"));
        assertEquals("稍等一下", sessions.get(0).get("lastMessage"));
        assertEquals(2L, sessions.get(0).get("unreadCount"));
        assertEquals(0L, sessions.get(1).get("unreadCount"));
        assertEquals(1L, sessions.get(2).get("unreadCount"));
        assertEquals("李康复", sessions.get(0).get("peerName"));
        assertEquals(Boolean.TRUE, sessions.get(2).get("readOnly"));
        assertEquals("completed", sessions.get(2).get("requestStatus"));
    }

    @Test
    void unreadCountReturnsTotalAndPerSession() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession s1 = session(1L, 31L, "active", now.minusDays(2), null);
        ChatSession s2 = session(2L, 32L, "active", now.minusDays(1), null);
        when(chatSessionMapper.selectList(any())).thenReturn(List.of(s1, s2));
        when(chatMessageMapper.selectCount(any())).thenReturn(2L, 3L);

        Map<String, Object> result = chatService.unreadCount(2L, "patient");

        assertEquals(5L, result.get("unreadCount"));
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("sessions");
        assertEquals(2, items.size());
        assertEquals(31L, items.get(0).get("requestId"));
        assertEquals(2L, items.get(0).get("unreadCount"));
        assertEquals(32L, items.get(1).get("requestId"));
        assertEquals(3L, items.get(1).get("unreadCount"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void messagesMarksPeerMessagesReadAndReturnsSendableFlags() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = session(1L, 31L, "active", now.minusHours(2), null);
        when(chatSessionMapper.selectOne(any())).thenReturn(session);
        when(helpRequestMapper.selectById(31L)).thenReturn(request(31L, "serving"));
        when(chatMessageMapper.update(isNull(), any())).thenReturn(1);
        when(chatMessageMapper.selectList(any())).thenReturn(List.of(
                message(101L, 1L, 3L, "therapist", "你好", now.minusMinutes(2), 0),
                message(102L, 1L, 2L, "patient", "医生你好", now.minusMinutes(1), 1)));

        Map<String, Object> result = chatService.messages(2L, "patient", 31L);

        assertEquals(Boolean.TRUE, result.get("canSend"));
        assertEquals(Boolean.FALSE, result.get("readOnly"));
        assertEquals("serving", result.get("requestStatus"));
        assertEquals("李康复", result.get("peerName"));
        List<Map<String, Object>> messages = (List<Map<String, Object>>) result.get("messages");
        assertEquals(2, messages.size());
        assertEquals("你好", messages.get(0).get("content"));
        ArgumentCaptor<LambdaUpdateWrapper<ChatMessage>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(chatMessageMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getSqlSet().contains("is_read"));
        assertTrue(captor.getValue().getSqlSegment().contains("sender_role"));
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains("therapist"));
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains(0));
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains(1));
    }

    @Test
    void messagesAfterCompletionIsReadOnlyAndCannotSend() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = session(1L, 31L, "read_only", now.minusHours(2), now.minusMinutes(5));
        when(chatSessionMapper.selectOne(any())).thenReturn(session);
        when(helpRequestMapper.selectById(31L)).thenReturn(request(31L, "completed"));
        when(chatMessageMapper.update(isNull(), any())).thenReturn(0);
        when(chatMessageMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> result = chatService.messages(2L, "patient", 31L);

        assertEquals(Boolean.TRUE, result.get("readOnly"));
        assertEquals(Boolean.FALSE, result.get("canSend"));
        assertEquals("completed", result.get("requestStatus"));
    }

    @Test
    void sendRejectsReadOnlySessionOrNonServingRequestWithoutInserting() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession readOnly = session(1L, 31L, "read_only", now.minusHours(2), now.minusMinutes(5));
        ChatSession active = session(2L, 32L, "active", now.minusHours(2), null);
        when(chatSessionMapper.selectOne(any())).thenReturn(readOnly, active);
        when(helpRequestMapper.selectById(32L)).thenReturn(request(32L, "completed"));

        BusinessException readOnlyError = assertThrows(BusinessException.class,
                () -> chatService.send(2L, "patient", 31L, "完成后还想发"));
        BusinessException notServingError = assertThrows(BusinessException.class,
                () -> chatService.send(2L, "patient", 32L, "完成后还想发"));

        assertEquals(409, readOnlyError.getCode());
        assertTrue(readOnlyError.getMessage().contains("只读"));
        assertEquals(409, notServingError.getCode());
        assertTrue(notServingError.getMessage().contains("服务中"));
        verify(chatMessageMapper, never()).insert(any(ChatMessage.class));
    }

    @Test
    void sendInsertsMessageForServingActiveSession() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = session(1L, 31L, "active", now.minusHours(2), null);
        when(chatSessionMapper.selectOne(any())).thenReturn(session);
        when(helpRequestMapper.selectById(31L)).thenReturn(request(31L, "serving"));
        when(chatMessageMapper.insert(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(201L);
            return 1;
        });

        Map<String, Object> saved = chatService.send(3L, "therapist", 31L, "  请按计划训练  ");

        assertEquals("请按计划训练", saved.get("content"));
        assertEquals("therapist", saved.get("senderRole"));
        assertEquals("李康复", saved.get("senderName"));
        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(chatMessageMapper).insert(captor.capture());
        assertEquals(1L, captor.getValue().getSessionId());
        assertEquals(3L, captor.getValue().getSenderId());
        assertEquals("请按计划训练", captor.getValue().getContent());
        assertEquals(0, captor.getValue().getIsRead());
    }

    @Test
    void nonAssociatedTherapistIsForbiddenToReadOrSend() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = session(1L, 31L, "active", now.minusHours(2), null);
        when(chatSessionMapper.selectOne(any())).thenReturn(session);
        Therapist other = new Therapist();
        other.setId(99L);
        other.setUserId(8L);
        when(therapistMapper.selectOne(any())).thenReturn(other);

        BusinessException readError = assertThrows(BusinessException.class,
                () -> chatService.messages(8L, "therapist", 31L));
        BusinessException sendError = assertThrows(BusinessException.class,
                () -> chatService.send(8L, "therapist", 31L, "越权消息"));

        assertEquals(403, readError.getCode());
        assertEquals(403, sendError.getCode());
        verify(chatMessageMapper, never()).update(isNull(), any());
        verify(chatMessageMapper, never()).insert(any(ChatMessage.class));
        verify(helpRequestMapper, never()).selectById(any());
    }

    @Test
    void nonOwnerPatientIsForbiddenToReadOrSend() {
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = session(1L, 31L, "active", now.minusHours(2), null);
        when(chatSessionMapper.selectOne(any())).thenReturn(session);
        Patient other = new Patient();
        other.setId(6L);
        other.setUserId(7L);
        when(patientMapper.selectOne(any())).thenReturn(other);

        BusinessException readError = assertThrows(BusinessException.class,
                () -> chatService.messages(7L, "patient", 31L));
        BusinessException sendError = assertThrows(BusinessException.class,
                () -> chatService.send(7L, "patient", 31L, "越权消息"));

        assertEquals(403, readError.getCode());
        assertEquals(403, sendError.getCode());
        verify(chatMessageMapper, never()).insert(any(ChatMessage.class));
    }

    @Test
    void missingSessionReturnsNotFoundInsteadOfLeakingEmptyChat() {
        when(chatSessionMapper.selectOne(any())).thenReturn(null);

        BusinessException e = assertThrows(BusinessException.class,
                () -> chatService.messages(2L, "patient", 31L));

        assertEquals(404, e.getCode());
        assertTrue(e.getMessage().contains("会话不存在"));
    }
}
