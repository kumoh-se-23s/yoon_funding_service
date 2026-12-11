package server.service;

import server.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ImageFileServiceTest {
    @TempDir Path temp;

    @Test
    void 이미지는_다른_폴더로_받아도_원본과_같아야_한다() throws Exception {
        byte[] bytes = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        Path original = temp.resolve("upload").resolve("photo.png");
        Files.createDirectories(original.getParent());
        Files.write(original, bytes);
        Path downloaded = temp.resolve("download").resolve("photo.png");
        assertTrue(ImageFileService.downloadAndVerify(bytes, original, downloaded));
        assertArrayEquals(bytes, Files.readAllBytes(downloaded));
        assertThrows(BusinessException.class, () ->
                ImageFileService.downloadAndVerify(bytes, original, original.getParent().resolve("copy.png")));
    }
}
