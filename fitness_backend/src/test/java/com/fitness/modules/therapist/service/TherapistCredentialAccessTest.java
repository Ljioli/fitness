package com.fitness.modules.therapist.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.common.BusinessException;
import com.fitness.common.FileStorage;
import com.fitness.entity.Therapist;
import com.fitness.entity.TherapistCredential;
import com.fitness.entity.User;
import com.fitness.mapper.TherapistCredentialMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.security.JwtInterceptor;
import com.fitness.security.JwtUtil;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 证件文件访问控制：未登录 401、患者/非本人康复师 403、管理员与本人可读、缺失文件 404。
 */
@ExtendWith(MockitoExtension.class)
class TherapistCredentialAccessTest {

    private static final byte[] PNG = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 4, 5, 6};

    private TherapistCredentialMapper credentialMapper;
    private TherapistMapper therapistMapper;
    private FileStorage fileStorage;
    private TherapistCredentialService service;
    private TherapistCredential credential;

    @TempDir
    Path tempDir;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : List.of(Therapist.class, TherapistCredential.class, User.class)) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @BeforeEach
    void setUp() {
        credentialMapper = mock(TherapistCredentialMapper.class);
        therapistMapper = mock(TherapistMapper.class);
        fileStorage = new FileStorage(tempDir.toString());
        service = new TherapistCredentialService(credentialMapper, therapistMapper, fileStorage);

        FileStorage.StoredFile stored = fileStorage.storeCredential(
                new MockMultipartFile("file", "cert.png", "image/png", PNG));
        credential = new TherapistCredential();
        credential.setId(5L);
        credential.setTherapistId(1L);
        credential.setCredentialType("康复治疗师资格证");
        credential.setCredentialNo("RT-001");
        credential.setIssuer("省卫健委");
        credential.setStoredName(stored.storedName());
        credential.setContentType("image/png");
        lenient().when(credentialMapper.selectById(5L)).thenReturn(credential);
    }

    private static Therapist therapist(Long id, Long userId) {
        Therapist t = new Therapist();
        t.setId(id);
        t.setUserId(userId);
        return t;
    }

    @Test
    void patientRoleIsForbidden() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.loadFile(5L, 2L, "patient"));
        assertEquals(403, e.getCode());
        assertTrue(e.getMessage().contains("无权查看"));
        verify(therapistMapper, never()).selectOne(any());
    }

    @Test
    void unknownOrMissingRoleIsForbidden() {
        BusinessException e1 = assertThrows(BusinessException.class,
                () -> service.loadFile(5L, 3L, null));
        assertEquals(403, e1.getCode());
        BusinessException e2 = assertThrows(BusinessException.class,
                () -> service.loadFile(5L, null, "therapist"));
        assertEquals(403, e2.getCode());
    }

    @Test
    void nonOwnerTherapistIsForbidden() {
        when(therapistMapper.selectOne(any())).thenReturn(therapist(2L, 4L));
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.loadFile(5L, 4L, "therapist"));
        assertEquals(403, e.getCode());
    }

    @Test
    void ownerTherapistCanLoadOwnCredential() {
        when(therapistMapper.selectOne(any())).thenReturn(therapist(1L, 3L));
        FileStorage.FileData data = service.loadFile(5L, 3L, "therapist");
        assertArrayEquals(PNG, data.bytes());
        assertEquals("image/png", data.contentType());
    }

    @Test
    void adminCanLoadAnyCredential() {
        FileStorage.FileData data = service.loadFile(5L, 1L, "admin");
        assertArrayEquals(PNG, data.bytes());
        verify(therapistMapper, never()).selectOne(any());
    }

    @Test
    void missingCredentialReturnsNotFound() {
        when(credentialMapper.selectById(99L)).thenReturn(null);
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.loadFile(99L, 1L, "admin"));
        assertEquals(404, e.getCode());
    }

    @Test
    void missingStoredFileReturnsNotFound() throws Exception {
        Files.delete(tempDir.resolve(FileStorage.CREDENTIAL_DIR).resolve(credential.getStoredName()));
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.loadFile(5L, 1L, "admin"));
        assertEquals(404, e.getCode());
    }

    @Test
    void unauthenticatedRequestIsRejectedByJwtInterceptorWith401() throws Exception {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        UserMapper userMapper = mock(UserMapper.class);
        TherapistMapper tMapper = mock(TherapistMapper.class);
        JwtInterceptor interceptor = new JwtInterceptor(jwtUtil, new ObjectMapper(), userMapper, tMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/credentials/5/file");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertFalse(allowed);
        assertTrue(response.getContentAsString().contains("\"code\":401"));
        verify(jwtUtil, never()).parseToken(any());
    }
}
