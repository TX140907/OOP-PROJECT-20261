package sanbaka.assets;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Định vị thư mục gốc ứng dụng để nạp assets, DLL, cấu hình và file save theo đường dẫn di động. */
public final class AppPaths {
    private static final Path APP_ROOT = resolveAppRoot();

    private AppPaths() {}

    public static Path appRoot() {
        return APP_ROOT;
    }

    public static Path resolve(String first, String... more) {
        return APP_ROOT.resolve(Paths.get(first, more));
    }

    public static File resolveFile(String relativePath) {
        return APP_ROOT.resolve(relativePath).toFile();
    }

    public static File findFirstExistingFile(String... relativePaths) {
        if (relativePaths == null) return null;
        for (String path : relativePaths) {
            if (path == null || path.isBlank()) continue;
            File fromRoot = APP_ROOT.resolve(path).toFile();
            if (fromRoot.isFile()) return fromRoot;
            File fromCwd = new File(path);
            if (fromCwd.isFile()) return fromCwd;
        }
        return null;
    }

    public static File saveFile() {
        return APP_ROOT.resolve(".sanbaka_svbk_progress.properties").toFile();
    }

    private static Path resolveAppRoot() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        if (hasAssetsDir(cwd)) return cwd;
        Path nested = cwd.resolve("OOP-PROJECT-20261");
        if (hasAssetsDir(nested)) return nested;

        try {
            var codeSource = AppPaths.class.getProtectionDomain().getCodeSource();
            if (codeSource != null && codeSource.getLocation() != null) {
                Path location = Paths.get(codeSource.getLocation().toURI()).toAbsolutePath().normalize();
                Path found = findAssetsAncestor(Files.isRegularFile(location) ? location.getParent() : location, 4);
                if (found != null) return found;
            }
        } catch (Exception ignored) {}

        try {
            var cmd = ProcessHandle.current().info().command();
            if (cmd.isPresent()) {
                Path exeDir = Paths.get(cmd.get()).toAbsolutePath().normalize().getParent();
                Path found = findAssetsAncestor(exeDir, 2);
                if (found != null) return found;
            }
        } catch (Exception ignored) {}

        return cwd;
    }

    private static Path findAssetsAncestor(Path start, int maxUp) {
        Path current = start;
        for (int i = 0; i <= maxUp && current != null; i++) {
            if (hasAssetsDir(current)) return current;
            current = current.getParent();
        }
        return null;
    }

    private static boolean hasAssetsDir(Path dir) {
        return dir != null && Files.isDirectory(dir.resolve("assets"));
    }
}
