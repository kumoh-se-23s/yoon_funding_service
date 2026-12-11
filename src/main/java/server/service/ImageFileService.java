package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** 네트워크 연결 전 파일 업로드·다운로드 검사용 유틸리티. */
public final class ImageFileService {
    private ImageFileService() { }

    public static byte[] readImage(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE, "파일을 찾을 수 없습니다: " + file);
        }
        if (Files.size(file) > 65535) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE, "BLOB 제한(65535바이트)을 초과했습니다.");
        }
        byte[] bytes = Files.readAllBytes(file);
        ProjectRules.validateImage(bytes);
        return bytes;
    }

    /** 다운로드는 다른 경로로 저장한 후 원본의 SHA-256과 비교할 수 있게 한다. */
    public static boolean downloadAndVerify(byte[] data, Path original, Path destination) throws IOException {
        ProjectRules.validateImage(data);
        Path from = original.toAbsolutePath().normalize().getParent();
        Path to = destination.toAbsolutePath().normalize().getParent();
        if (from == null || from.equals(to)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "원본 이미지와 다른 폴더를 다운로드 경로로 지정해 주세요.");
        }
        Files.createDirectories(to);
        Files.write(destination, data);
        return MessageDigest.isEqual(sha256(Files.readAllBytes(original)), sha256(Files.readAllBytes(destination)));
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
