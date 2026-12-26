package com.fitness.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 受控文件存储：头像与康复师证件材料。
 * 仅允许白名单扩展名并通过文件头魔数校验；存储名使用随机 UUID，不使用用户原始文件名，
 * 读取时仅接受随机文件名格式，防止路径穿越与可执行文件上传。
 */
@Component
public class FileStorage {

    public static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    public static final String AVATAR_DIR = "avatars";
    public static final String CREDENTIAL_DIR = "therapist-credentials";

    private static final Set<String> CREDENTIAL_EXTS = Set.of("jpg", "jpeg", "png", "pdf");
    private static final Set<String> IMAGE_EXTS = Set.of("jpg", "jpeg", "png");
    private static final Pattern STORED_NAME = Pattern.compile("^[a-f0-9]{32}\\.(jpg|jpeg|png|pdf)$");

    private final Path root;

    public FileStorage(@Value("${fitness.upload.root:./uploads}") String root) {
        this.root = Paths.get(root).toAbsolutePath().normalize();
    }

    public StoredFile storeAvatar(MultipartFile file) {
        return store(file, AVATAR_DIR, IMAGE_EXTS, "头像或照片", "仅支持 JPG、PNG 格式的图片");
    }

    public StoredFile storeCredential(MultipartFile file) {
        return store(file, CREDENTIAL_DIR, CREDENTIAL_EXTS, "证件材料", "仅支持 JPG、PNG、PDF 格式的证件文件");
    }

    private StoredFile store(MultipartFile file, String subdir, Set<String> allowedExts,
                             String label, String typeMessage) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请选择要上传的" + label);
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + "大小不能超过5MB");
        }
        String original = sanitizeOriginalName(file.getOriginalFilename());
        String ext = extensionOf(original);
        if (!allowedExts.contains(ext)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + typeMessage);
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ResultCode.SERVER_ERROR.getCode(), label + "读取失败，请重试");
        }
        if (bytes.length > MAX_FILE_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + "大小不能超过5MB");
        }
        if (!matchesMagic(ext, bytes)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    label + "内容与文件类型不符，请上传真实的 JPG、PNG 或 PDF 文件");
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path dir = root.resolve(subdir).normalize();
        Path target = dir.resolve(storedName).normalize();
        if (!target.startsWith(dir)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "非法的文件存储路径");
        }
        try {
            Files.createDirectories(dir);
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new BusinessException(ResultCode.SERVER_ERROR.getCode(), label + "保存失败，请稍后重试");
        }
        return new StoredFile(storedName, original, bytes.length, contentTypeOf(ext));
    }

    public FileData loadAvatar(String storedName) {
        return load(AVATAR_DIR, storedName);
    }

    public FileData loadCredential(String storedName) {
        return load(CREDENTIAL_DIR, storedName);
    }

    public void deleteAvatarQuietly(String storedName) {
        deleteQuietly(AVATAR_DIR, storedName);
    }

    public void deleteCredentialQuietly(String storedName) {
        deleteQuietly(CREDENTIAL_DIR, storedName);
    }

    private FileData load(String subdir, String storedName) {
        if (storedName == null || !STORED_NAME.matcher(storedName).matches()) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "文件不存在");
        }
        Path dir = root.resolve(subdir).normalize();
        Path target = dir.resolve(storedName).normalize();
        if (!target.startsWith(dir) || !Files.isRegularFile(target)) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "文件不存在");
        }
        try {
            byte[] bytes = Files.readAllBytes(target);
            String ext = extensionOf(storedName);
            return new FileData(bytes, contentTypeOf(ext), ext);
        } catch (IOException e) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "文件不存在或无法读取");
        }
    }

    private void deleteQuietly(String subdir, String storedName) {
        if (storedName == null || !STORED_NAME.matcher(storedName).matches()) {
            return;
        }
        try {
            Path dir = root.resolve(subdir).normalize();
            Path target = dir.resolve(storedName).normalize();
            if (target.startsWith(dir)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // 清理失败不影响主流程
        }
    }

    public static String sanitizeOriginalName(String name) {
        if (name == null) {
            return "";
        }
        String n = name.replace('\\', '/');
        int idx = n.lastIndexOf('/');
        if (idx >= 0) {
            n = n.substring(idx + 1);
        }
        n = n.replaceAll("[\\r\\n\\t]", "").trim();
        return n.length() > 255 ? n.substring(n.length() - 255) : n;
    }

    public static String extensionOf(String name) {
        if (name == null) {
            return "";
        }
        int i = name.lastIndexOf('.');
        if (i < 0 || i == name.length() - 1) {
            return "";
        }
        return name.substring(i + 1).toLowerCase(Locale.ROOT);
    }

    public static boolean matchesMagic(String ext, byte[] b) {
        if (b == null) {
            return false;
        }
        switch (ext == null ? "" : ext.toLowerCase(Locale.ROOT)) {
            case "jpg":
            case "jpeg":
                return b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
            case "png":
                return b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47
                        && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A;
            case "pdf":
                return b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-';
            default:
                return false;
        }
    }

    public static String contentTypeOf(String ext) {
        switch (ext == null ? "" : ext.toLowerCase(Locale.ROOT)) {
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "png":
                return "image/png";
            case "pdf":
                return "application/pdf";
            default:
                return "application/octet-stream";
        }
    }

    public record StoredFile(String storedName, String originalName, long size, String contentType) {
    }

    public record FileData(byte[] bytes, String contentType, String ext) {
    }
}
