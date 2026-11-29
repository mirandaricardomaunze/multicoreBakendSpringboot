package mz.multicore.erp.desktop.config;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes local desktop data files atomically: the value goes to a sibling temporary file that then replaces the
 * target, so a crash or power cut mid-write never leaves a truncated file behind.
 */
public final class AtomicJsonFile {

    private AtomicJsonFile() {}

    public static void write(ObjectMapper mapper, Path file, Object value) throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        mapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), value);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
