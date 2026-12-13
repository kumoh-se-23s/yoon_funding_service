package client.view;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.AWTError;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 콘솔에서 선택한 사진 한 장을 표시한다. 창을 닫으면 기존 콘솔 입력으로 돌아간다. */
final class PhotoViewer {
    private PhotoViewer() { }

    static void show(String title, byte[] data) {
        try {
            BufferedImage image = decode(data);
            if (GraphicsEnvironment.isHeadless()) {
                System.out.println(title + " · 화면을 사용할 수 없어 임시 파일로 저장했습니다. " + saveTemp(data));
                return;
            }
            Runnable open = () -> {
                Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
                BufferedImage preview = fit(image, screen.width * 4 / 5, screen.height * 3 / 4);
                JOptionPane.showOptionDialog(null, new ImageIcon(preview), title,
                        JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, new String[]{"닫기"}, "닫기");
            };
            if (SwingUtilities.isEventDispatchThread()) open.run();
            else SwingUtilities.invokeAndWait(open);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException | InvocationTargetException | AWTError e) {
            System.out.println("사진을 열 수 없습니다. 이미지 형식과 실행 환경을 확인해 주세요.");
        }
    }

    // 파일명에 의존하지 않고 실제 형식과 크기를 확인한다. 큰 사진은 축소해서 읽는다.
    static BufferedImage decode(byte[] data) throws IOException {
        if (data == null || data.length == 0 || data.length > 16_777_215) {
            throw new IOException("사진 크기 오류");
        }
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("이미지 형식 오류");
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!"png".equalsIgnoreCase(format) && !"jpeg".equalsIgnoreCase(format)) {
                    throw new IOException("지원하지 않는 이미지 형식");
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || (long) width * height > 100_000_000L) {
                    throw new IOException("해상도 범위 초과");
                }
                int step = (Math.max(width, height) + 2047) / 2048;
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, params);
            } finally {
                reader.dispose();
            }
        }
    }

    static BufferedImage fit(BufferedImage image, int maxWidth, int maxHeight) {
        double scale = Math.min((double) maxWidth / image.getWidth(), (double) maxHeight / image.getHeight());
        if (scale >= 1) return image;
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = resized.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return resized;
    }

    // 창을 열 수 없는 콘솔에서는 검증한 원본을 고유한 경로에 보존한다.
    static Path saveTemp(byte[] data) throws IOException {
        String suffix = (data[0] & 0xff) == 0x89 ? ".png" : ".jpg";
        return Files.write(Files.createTempFile("funding-photo-", suffix), data);
    }
}
