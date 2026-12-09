package sanbaka.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntConsumer;
import javax.imageio.ImageIO;

/** Nạp PNG đặt trong assets hoặc classpath; ảnh vắng mặt thì dùng hình vẽ Java. */
public final class ArtAssets {
    private static final Map<String, Optional<BufferedImage>> CACHE = new ConcurrentHashMap<>();

    private ArtAssets() {}

    public static BufferedImage load(String objectFolder, String imageName) {
        String relative = objectFolder == null || objectFolder.isBlank()
                ? imageName : objectFolder + "/" + imageName;
        return CACHE.computeIfAbsent(relative, ArtAssets::read).orElse(null);
    }

    /** Decode every object sprite during the splash instead of stalling on its first draw. */
    public static void preloadAll(IntConsumer progress) {
        IntConsumer listener = progress == null ? value -> {} : progress;
        Path root = AppPaths.resolve("assets", "objects");
        if (!Files.isDirectory(root)) {
            root = Paths.get("assets", "objects");
        }
        if (!Files.isDirectory(root)) {
            listener.accept(100);
            return;
        }

        try (var files = Files.walk(root)) {
            List<Path> images = files.filter(Files::isRegularFile)
                    .filter(ArtAssets::isImageFile)
                    .toList();
            int total = images.size();
            if (total == 0) {
                listener.accept(100);
                return;
            }
            listener.accept(0);
            for (int i = 0; i < total; i++) {
                Path image = images.get(i);
                String folder = root.relativize(image.getParent()).toString().replace('\\', '/');
                load(folder, image.getFileName().toString());
                if ((i + 1) % 4 == 0 || i + 1 == total) {
                    listener.accept((i + 1) * 100 / total);
                }
            }
        } catch (IOException ignored) {
            listener.accept(100);
        }
    }

    private static boolean isImageFile(Path path) {
        String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")
                || name.endsWith(".gif");
    }

    /** Tạo BufferedImage tương thích trực tiếp với phần cứng GPU (VRAM) để vẽ nhanh nhất. */
    public static BufferedImage createCompatibleImage(int width, int height) {
        try {
            if (!java.awt.GraphicsEnvironment.isHeadless()) {
                java.awt.GraphicsConfiguration gc = java.awt.GraphicsEnvironment
                        .getLocalGraphicsEnvironment()
                        .getDefaultScreenDevice()
                        .getDefaultConfiguration();
                if (gc != null) {
                    return gc.createCompatibleImage(width, height, java.awt.Transparency.TRANSLUCENT);
                }
            }
        } catch (Exception ignored) {}
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    private static Optional<BufferedImage> read(String relative) {
        // 1. Thử tìm trực tiếp từ thư mục assets nằm ngoài cùng của dự án
        Optional<BufferedImage> image = searchFrom(AppPaths.appRoot(), relative);
        if (image.isPresent()) return image;

        Path cwd = Paths.get("").toAbsolutePath();
        image = searchFrom(cwd, relative);
        if (image.isPresent()) return image;

        try {
            Path classes = Paths.get(ArtAssets.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (classes.toFile().isFile()) classes = classes.getParent();
            image = searchFrom(classes, relative);
            if (image.isPresent()) return image;
        } catch (Exception ignored) {}

        // 2. Fallback qua ClassLoader nếu thư mục assets được gắn vào classpath
        String[] resourcePrefixes = {
            "/objects/" + relative,
            "/assets/objects/" + relative,
            "/assets/" + relative,
            "/" + relative
        };
        for (String res : resourcePrefixes) {
            try (InputStream in = ArtAssets.class.getResourceAsStream(res)) {
                if (in != null) {
                    BufferedImage img = ImageIO.read(in);
                    if (img != null) return toCompatible(img);
                }
            } catch (Exception ignored) {}
        }

        return Optional.empty();
    }

    private static Optional<BufferedImage> toCompatible(BufferedImage src) {
        if (src == null) return Optional.empty();
        BufferedImage comp = createCompatibleImage(src.getWidth(), src.getHeight());
        java.awt.Graphics2D g = comp.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        src.flush();
        return Optional.of(comp);
    }

    private static Optional<BufferedImage> searchFrom(Path start, String relative) {
        for (Path dir = start; dir != null; dir = dir.getParent()) {
            Path[] candidatePaths = {
                dir.resolve("assets/objects").resolve(relative),
                dir.resolve("assets").resolve(relative)
            };
            for (Path candidate : candidatePaths) {
                Optional<BufferedImage> image = readFile(candidate);
                if (image.isPresent()) return image;
            }
        }
        return Optional.empty();
    }

    private static Optional<BufferedImage> readFile(Path path) {
        if (!path.toFile().isFile()) return Optional.empty();
        try {
            return toCompatible(ImageIO.read(path.toFile()));
        } catch (IOException ignored) {
            return Optional.empty();
        }
    }
}

