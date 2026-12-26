package com.fitness.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 受控文件存储安全校验：类型白名单、魔数校验、5MB 上限、随机命名与路径穿越防护。
 */
class FileStorageTest {

    private static final byte[] PNG = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 9, 8, 7};
    private static final byte[] JPG = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2};
    private static final byte[] PDF = "%PDF-1.7\nbody".getBytes(StandardCharsets.UTF_8);
    private static final byte[] EXE = new byte[]{'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00};

    private FileStorage storage;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        storage = new FileStorage(tempDir.toString());
    }

    private static MockMultipartFile file(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "application/octet-stream", bytes);
    }

    @Test
    void credentialRejectsExecutableAndDisguisedFiles() {
        BusinessException exe = assertThrows(BusinessException.class,
                () -> storage.storeCredential(file("virus.exe", EXE)));
        assertEquals(400, exe.getCode());
        assertTrue(exe.getMessage().contains("仅支持 JPG、PNG、PDF"));

        BusinessException fakeJpg = assertThrows(BusinessException.class,
                () -> storage.storeCredential(file("photo.jpg", EXE)));
        assertEquals(400, fakeJpg.getCode());
        assertTrue(fakeJpg.getMessage().contains("内容与文件类型不符"));

        BusinessException fakePdf = assertThrows(BusinessException.class,
                () -> storage.storeCredential(file("doc.pdf", PNG)));
        assertEquals(400, fakePdf.getCode());
        assertTrue(fakePdf.getMessage().contains("内容与文件类型不符"));

        BusinessException noExt = assertThrows(BusinessException.class,
                () -> storage.storeCredential(file("noext", PNG)));
        assertEquals(400, noExt.getCode());
    }

    @Test
    void credentialRejectsOversizedFile() {
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PDF, 0, big, 0, PDF.length);
        BusinessException e = assertThrows(BusinessException.class,
                () -> storage.storeCredential(file("big.pdf", big)));
        assertEquals(400, e.getCode());
        assertTrue(e.getMessage().contains("5MB"));
    }

    @Test
    void avatarRejectsPdfAndOversizedImage() {
        BusinessException pdf = assertThrows(BusinessException.class,
                () -> storage.storeAvatar(file("photo.pdf", PDF)));
        assertEquals(400, pdf.getCode());
        assertTrue(pdf.getMessage().contains("仅支持 JPG、PNG"));

        byte[] big = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, big, 0, PNG.length);
        BusinessException oversized = assertThrows(BusinessException.class,
                () -> storage.storeAvatar(file("big.png", big)));
        assertEquals(400, oversized.getCode());
        assertTrue(oversized.getMessage().contains("5MB"));
    }

    @Test
    void storedNamesAreRandomAndLoadRejectsTraversal() {
        FileStorage.StoredFile stored = storage.storeCredential(file("../../evil name.png", PNG));
        assertTrue(stored.storedName().matches("^[a-f0-9]{32}\\.png$"));
        assertFalse(stored.storedName().contains("evil"));
        assertEquals("evil name.png", stored.originalName());
        assertEquals("image/png", stored.contentType());

        FileStorage.FileData data = storage.loadCredential(stored.storedName());
        assertArrayEquals(PNG, data.bytes());
        assertEquals("image/png", data.contentType());
        assertEquals("png", data.ext());

        BusinessException traversal1 = assertThrows(BusinessException.class,
                () -> storage.loadCredential("../" + stored.storedName()));
        assertEquals(404, traversal1.getCode());
        BusinessException traversal2 = assertThrows(BusinessException.class,
                () -> storage.loadCredential("..\\" + stored.storedName()));
        assertEquals(404, traversal2.getCode());
        BusinessException wrongDir = assertThrows(BusinessException.class,
                () -> storage.loadAvatar(stored.storedName()));
        assertEquals(404, wrongDir.getCode());
    }

    @Test
    void loadMissingOrInvalidNameReturnsNotFound() {
        BusinessException missing = assertThrows(BusinessException.class,
                () -> storage.loadCredential("0123456789abcdef0123456789abcdef.png"));
        assertEquals(404, missing.getCode());
        BusinessException invalid = assertThrows(BusinessException.class,
                () -> storage.loadCredential("abc.png"));
        assertEquals(404, invalid.getCode());
        BusinessException nullName = assertThrows(BusinessException.class,
                () -> storage.loadCredential(null));
        assertEquals(404, nullName.getCode());
    }

    @Test
    void avatarStoresJpgAndLoads() {
        FileStorage.StoredFile stored = storage.storeAvatar(file("me.JPG", JPG));
        assertTrue(stored.storedName().matches("^[a-f0-9]{32}\\.jpg$"));
        FileStorage.FileData data = storage.loadAvatar(stored.storedName());
        assertArrayEquals(JPG, data.bytes());
        assertEquals("image/jpeg", data.contentType());
    }
}
