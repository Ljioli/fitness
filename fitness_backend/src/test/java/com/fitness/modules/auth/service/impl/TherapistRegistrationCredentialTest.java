package com.fitness.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.common.FileStorage;
import com.fitness.entity.Dict;
import com.fitness.entity.Notice;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.TherapistCredential;
import com.fitness.entity.User;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.NoticeMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.TherapistCredentialMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.auth.dto.CredentialMetaRequest;
import com.fitness.modules.auth.dto.RegisterTherapistRequest;
import com.fitness.security.JwtUtil;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 康复师注册证件上传单元测试：无证件/非法类型/超大文件/头像/元数据校验，
 * 以及随机命名存储、数据库写入与失败清理。
 */
@ExtendWith(MockitoExtension.class)
class TherapistRegistrationCredentialTest {

    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
    private static final byte[] JPG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};
    private static final byte[] PDF_BYTES = "%PDF-1.4\n1 0 obj\n".getBytes(StandardCharsets.UTF_8);
    private static final byte[] EXE_BYTES = new byte[]{'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};

    private UserMapper userMapper;
    private PatientMapper patientMapper;
    private TherapistMapper therapistMapper;
    private DictMapper dictMapper;
    private NoticeMapper noticeMapper;
    private JwtUtil jwtUtil;
    private TherapistCredentialMapper credentialMapper;
    private FileStorage fileStorage;
    private AuthServiceImpl service;

    @TempDir
    Path tempDir;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : List.of(User.class, Patient.class, Therapist.class, TherapistCredential.class,
                Dict.class, Notice.class)) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @BeforeEach
    void setUp() {
        userMapper = org.mockito.Mockito.mock(UserMapper.class);
        patientMapper = org.mockito.Mockito.mock(PatientMapper.class);
        therapistMapper = org.mockito.Mockito.mock(TherapistMapper.class);
        dictMapper = org.mockito.Mockito.mock(DictMapper.class);
        noticeMapper = org.mockito.Mockito.mock(NoticeMapper.class);
        jwtUtil = org.mockito.Mockito.mock(JwtUtil.class);
        credentialMapper = org.mockito.Mockito.mock(TherapistCredentialMapper.class);
        fileStorage = new FileStorage(tempDir.toString());
        service = new AuthServiceImpl(userMapper, patientMapper, therapistMapper, dictMapper, noticeMapper,
                jwtUtil, credentialMapper, fileStorage);

        lenient().when(userMapper.selectCount(any())).thenReturn(0L);
        lenient().when(dictMapper.selectCount(any())).thenReturn(1L);
        lenient().when(userMapper.insert(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(100L);
            return 1;
        });
        lenient().when(therapistMapper.insert(any(Therapist.class))).thenAnswer(inv -> {
            Therapist t = inv.getArgument(0);
            t.setId(200L);
            return 1;
        });
        lenient().when(credentialMapper.insert(any(TherapistCredential.class))).thenReturn(1);
    }

    private static RegisterTherapistRequest validRequest() {
        RegisterTherapistRequest r = new RegisterTherapistRequest();
        r.setUsername("therapist_new");
        r.setPassword("123456");
        r.setRealName("张康复");
        r.setPhone("13800000000");
        r.setSpecialty("运动损伤康复");
        r.setTitle("康复治疗师");
        r.setInstitution("市康复医院");
        r.setYearsOfExperience(5);
        r.setIntroduction("擅长运动损伤康复评估与训练");
        r.setCredentials(new ArrayList<>(List.of(meta("康复治疗师资格证", "RT-2026-001", "省卫生健康委员会", "2030-12-31"))));
        return r;
    }

    private static CredentialMetaRequest meta(String type, String no, String issuer, String validUntil) {
        CredentialMetaRequest c = new CredentialMetaRequest();
        c.setCredentialType(type);
        c.setCredentialNo(no);
        c.setIssuer(issuer);
        c.setValidUntil(validUntil);
        return c;
    }

    private static MockMultipartFile file(String field, String name, String contentType, byte[] bytes) {
        return new MockMultipartFile(field, name, contentType, bytes);
    }

    private static MockMultipartFile avatarPng() {
        return file("avatar", "photo.png", "image/png", PNG_BYTES);
    }

    private static MockMultipartFile credentialPng(String name) {
        return file("credentialFiles", name, "image/png", PNG_BYTES);
    }

    private static MockMultipartFile credentialPdf(String name) {
        return file("credentialFiles", name, "application/pdf", PDF_BYTES);
    }

    private long storedFileCount() throws Exception {
        if (!Files.exists(tempDir)) {
            return 0;
        }
        try (Stream<Path> walk = Files.walk(tempDir)) {
            return walk.filter(Files::isRegularFile).count();
        }
    }

    @Test
    void registerWithoutCredentialsIsRejected() throws Exception {
        RegisterTherapistRequest noMeta = validRequest();
        noMeta.setCredentials(new ArrayList<>());
        BusinessException e1 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(noMeta, avatarPng(), List.of()));
        assertEquals(400, e1.getCode());
        assertTrue(e1.getMessage().contains("证件"));

        RegisterTherapistRequest noFiles = validRequest();
        BusinessException e2 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(noFiles, avatarPng(), null));
        assertEquals(400, e2.getCode());
        assertTrue(e2.getMessage().contains("证件"));

        verify(userMapper, never()).insert(any(User.class));
        verify(therapistMapper, never()).insert(any(Therapist.class));
        assertEquals(0, storedFileCount());
    }

    @Test
    void registerRejectsInvalidCredentialFileType() throws Exception {
        RegisterTherapistRequest req = validRequest();
        MockMultipartFile exe = file("credentialFiles", "tool.exe", "application/octet-stream", EXE_BYTES);
        BusinessException e1 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(req, avatarPng(), List.of(exe)));
        assertEquals(400, e1.getCode());
        assertTrue(e1.getMessage().contains("仅支持 JPG、PNG、PDF"));

        MockMultipartFile fakeJpg = file("credentialFiles", "fake.jpg", "image/jpeg", EXE_BYTES);
        BusinessException e2 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(req, avatarPng(), List.of(fakeJpg)));
        assertEquals(400, e2.getCode());
        assertTrue(e2.getMessage().contains("内容与文件类型不符"));

        verify(userMapper, never()).insert(any(User.class));
        assertEquals(0, storedFileCount());
    }

    @Test
    void registerRejectsOversizedCredentialFile() throws Exception {
        RegisterTherapistRequest req = validRequest();
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PNG_BYTES, 0, big, 0, PNG_BYTES.length);
        MockMultipartFile oversized = file("credentialFiles", "big.png", "image/png", big);
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.registerTherapist(req, avatarPng(), List.of(oversized)));
        assertEquals(400, e.getCode());
        assertTrue(e.getMessage().contains("5MB"));
        verify(userMapper, never()).insert(any(User.class));
        assertEquals(0, storedFileCount());
    }

    @Test
    void registerRejectsMoreThanFiveCredentials() {
        RegisterTherapistRequest req = validRequest();
        List<CredentialMetaRequest> metas = new ArrayList<>();
        List<MultipartFile> files = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            metas.add(meta("资格证", "NO-" + i, "发证机构", null));
            files.add(credentialPng("c" + i + ".png"));
        }
        req.setCredentials(metas);
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.registerTherapist(req, avatarPng(), files));
        assertEquals(400, e.getCode());
        assertTrue(e.getMessage().contains("最多上传5份"));
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void registerRejectsMissingOrInvalidAvatar() throws Exception {
        RegisterTherapistRequest req = validRequest();
        BusinessException e1 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(req, null, List.of(credentialPng("c.png"))));
        assertEquals(400, e1.getCode());
        assertTrue(e1.getMessage().contains("头像或照片"));

        MockMultipartFile pdfAvatar = file("avatar", "photo.pdf", "application/pdf", PDF_BYTES);
        BusinessException e2 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(req, pdfAvatar, List.of(credentialPng("c.png"))));
        assertEquals(400, e2.getCode());
        assertTrue(e2.getMessage().contains("仅支持 JPG、PNG"));

        verify(userMapper, never()).insert(any(User.class));
        assertEquals(0, storedFileCount());
    }

    @Test
    void registerRejectsInvalidCredentialMetadata() throws Exception {
        RegisterTherapistRequest blankNo = validRequest();
        blankNo.getCredentials().get(0).setCredentialNo("   ");
        BusinessException e1 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(blankNo, avatarPng(), List.of(credentialPng("c.png"))));
        assertEquals(400, e1.getCode());
        assertTrue(e1.getMessage().contains("证件编号不能为空"));

        RegisterTherapistRequest badDate = validRequest();
        badDate.getCredentials().get(0).setValidUntil("2026/01/01");
        BusinessException e2 = assertThrows(BusinessException.class,
                () -> service.registerTherapist(badDate, avatarPng(), List.of(credentialPng("c.png"))));
        assertEquals(400, e2.getCode());
        assertTrue(e2.getMessage().contains("有效期格式"));

        verify(userMapper, never()).insert(any(User.class));
        assertEquals(0, storedFileCount());
    }

    @Test
    void registerStoresRandomFilesAndPersistsTherapistWithCredentials() throws Exception {
        RegisterTherapistRequest req = validRequest();
        req.setCredentials(new ArrayList<>(List.of(
                meta("康复治疗师资格证", "RT-2026-001", "省卫生健康委员会", "2030-12-31"),
                meta("毕业证书", "GR-2020-888", "某某医科大学", null))));
        MockMultipartFile avatar = avatarPng();
        MockMultipartFile c1 = credentialPng("my-id-card.png");
        MockMultipartFile c2 = credentialPdf("diploma.pdf");

        service.registerTherapist(req, avatar, List.of(c1, c2));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertEquals("therapist_new", savedUser.getUsername());
        assertEquals("therapist", savedUser.getRole());
        assertEquals(1, savedUser.getEnabled());
        assertTrue(savedUser.getPassword().startsWith("$2"));
        assertFalse(savedUser.getPassword().contains("123456"));
        assertTrue(savedUser.getAvatarUrl().matches("^/api/auth/avatar/[a-f0-9]{32}\\.png$"));
        String avatarStoredName = savedUser.getAvatarUrl().substring("/api/auth/avatar/".length());
        assertTrue(Files.isRegularFile(tempDir.resolve(FileStorage.AVATAR_DIR).resolve(avatarStoredName)));

        ArgumentCaptor<Therapist> therapistCaptor = ArgumentCaptor.forClass(Therapist.class);
        verify(therapistMapper).insert(therapistCaptor.capture());
        Therapist savedTherapist = therapistCaptor.getValue();
        assertEquals(100L, savedTherapist.getUserId());
        assertEquals("市康复医院", savedTherapist.getInstitution());
        assertEquals(5, savedTherapist.getYearsOfExperience());
        assertEquals("pending", savedTherapist.getAuditStatus());
        assertEquals("self_register", savedTherapist.getSource());

        ArgumentCaptor<TherapistCredential> credCaptor = ArgumentCaptor.forClass(TherapistCredential.class);
        verify(credentialMapper, times(2)).insert(credCaptor.capture());
        List<TherapistCredential> savedCreds = credCaptor.getAllValues();
        assertEquals(200L, savedCreds.get(0).getTherapistId());
        assertEquals("康复治疗师资格证", savedCreds.get(0).getCredentialType());
        assertEquals("RT-2026-001", savedCreds.get(0).getCredentialNo());
        assertEquals("省卫生健康委员会", savedCreds.get(0).getIssuer());
        assertEquals(LocalDate.of(2030, 12, 31), savedCreds.get(0).getValidUntil());
        assertEquals("image/png", savedCreds.get(0).getContentType());
        assertTrue(savedCreds.get(0).getStoredName().matches("^[a-f0-9]{32}\\.png$"));
        assertFalse(savedCreds.get(0).getStoredName().contains("my-id-card"));
        assertEquals("my-id-card.png", savedCreds.get(0).getOriginalName());
        assertEquals("application/pdf", savedCreds.get(1).getContentType());
        assertTrue(savedCreds.get(1).getStoredName().matches("^[a-f0-9]{32}\\.pdf$"));
        assertEquals(null, savedCreds.get(1).getValidUntil());

        Path credDir = tempDir.resolve(FileStorage.CREDENTIAL_DIR);
        assertTrue(Files.isRegularFile(credDir.resolve(savedCreds.get(0).getStoredName())));
        assertTrue(Files.isRegularFile(credDir.resolve(savedCreds.get(1).getStoredName())));
        assertEquals(3, storedFileCount());
    }

    @Test
    void registerCleansUpStoredFilesWhenDatabaseInsertFails() throws Exception {
        when(userMapper.insert(any(User.class))).thenThrow(new RuntimeException("db down"));
        RegisterTherapistRequest req = validRequest();
        RuntimeException e = assertThrows(RuntimeException.class,
                () -> service.registerTherapist(req, avatarPng(), List.of(credentialPng("c.png"))));
        assertEquals("db down", e.getMessage());
        assertEquals(0, storedFileCount());
        verify(therapistMapper, never()).insert(any(Therapist.class));
        verify(credentialMapper, never()).insert(any(TherapistCredential.class));
    }
}
