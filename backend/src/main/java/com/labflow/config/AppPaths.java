package com.labflow.config;

import java.nio.file.Files;
import java.nio.file.Path;

public final class AppPaths {
    private AppPaths() {}

    public static Path resolveDataDir(String configuredDir) {
        if (configuredDir != null && !configuredDir.isBlank()) {
            return Path.of(configuredDir).toAbsolutePath().normalize();
        }
        Path cwd = Path.of("").toAbsolutePath().normalize();
        boolean inBackendModule = Files.isRegularFile(cwd.resolve("pom.xml"))
            && Files.isDirectory(cwd.resolve("../frontend").normalize());
        Path base = inBackendModule ? cwd.resolve("..").normalize() : cwd;
        return base.resolve("data").toAbsolutePath().normalize();
    }

    public static Path uploadsDir(String configuredDir) {
        return resolveDataDir(configuredDir).resolve("uploads").toAbsolutePath().normalize();
    }
}
