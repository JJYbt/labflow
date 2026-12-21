package com.labflow.config;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AppPathsTest {
    @Test
    void explicitDataDirIsPreserved() {
        Path resolved = AppPaths.resolveDataDir("./target/test-data");
        assertEquals(Path.of("./target/test-data").toAbsolutePath().normalize(), resolved);
        assertEquals(resolved.resolve("uploads"), AppPaths.uploadsDir("./target/test-data"));
    }

    @Test
    void blankDataDirResolvesToWorkspaceRootData() {
        Path resolved = AppPaths.resolveDataDir("");
        assertEquals("data", resolved.getFileName().toString());
        assertNotEquals("backend", resolved.getParent().getFileName().toString());
    }
}
