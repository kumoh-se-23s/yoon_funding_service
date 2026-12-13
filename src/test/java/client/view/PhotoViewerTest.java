package client.view;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PhotoViewerTest {
    private static byte[] encode(String format, int w, int h) throws IOException {
        var out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), format, out));
        return out.toByteArray();
    }

    @Test
    void 가로와_세로_비율을_유지하고_작은_사진은_확대하지_않는다() throws IOException {
        var landscape = PhotoViewer.decode(encode("jpeg", 800, 400));
        var portrait = PhotoViewer.decode(encode("png", 400, 800));
        assertSame(landscape, PhotoViewer.fit(landscape, 900, 900));
        var a = PhotoViewer.fit(landscape, 300, 200);
        var b = PhotoViewer.fit(portrait, 300, 200);
        assertEquals(300, a.getWidth());
        assertEquals(150, a.getHeight());
        assertEquals(100, b.getWidth());
        assertEquals(200, b.getHeight());
        assertTrue(PhotoViewer.decode(encode("png", 4096, 256)).getWidth() <= 2048);
    }

    @Test
    void 사진이_아니거나_손상됐으면_열지_않는다() throws IOException {
        assertThrows(IOException.class, () -> PhotoViewer.decode(null));
        assertThrows(IOException.class, () -> PhotoViewer.decode(new byte[0]));
        assertThrows(IOException.class, () -> PhotoViewer.decode(new byte[]{1, 2, 3}));
        assertThrows(IOException.class, () -> PhotoViewer.decode(new byte[]{(byte) 255, (byte) 216, (byte) 255, 0}));
        byte[] gif = encode("gif", 4, 4);
        assertThrows(IOException.class, () -> PhotoViewer.decode(gif));
    }

    @Test
    void 임시_파일도_원본_바이트와_형식을_유지한다() throws IOException {
        for (String type : new String[]{"png", "jpg"}) {
            byte[] data = encode(type, 80, 60);
            Path temp = PhotoViewer.saveTemp(data);
            try {
                assertTrue(temp.toString().endsWith("." + type));
                assertArrayEquals(data, Files.readAllBytes(temp));
            } finally {
                Files.deleteIfExists(temp);
            }
        }
    }
}
