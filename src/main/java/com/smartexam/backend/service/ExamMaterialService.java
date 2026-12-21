package com.smartexam.backend.service;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
@Service
public class ExamMaterialService {
    private final Path storageDir = Paths.get("uploads", "materials").toAbsolutePath().normalize();
    public Path storageDir() {
        return storageDir;
    }
    public String relativePath(String storedFileName) {
        return "uploads/materials/" + storedFileName;
    }
    public Path resolveStored(String storedFileName) {
        String safeName = Paths.get(storedFileName).getFileName().toString();
        Path path = storageDir.resolve(safeName).normalize();
        if (!path.startsWith(storageDir)) throw new IllegalArgumentException("Invalid stored file name");
        return path;
    }
    public void store(MultipartFile file, String storedFileName) throws IOException {
        Files.createDirectories(storageDir);
        Path target = resolveStored(storedFileName);
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
    public void deleteStored(String storedFileName) {
        if (storedFileName == null || storedFileName.isBlank()) return;
        try {
            Files.deleteIfExists(resolveStored(storedFileName));
        } catch (IOException | IllegalArgumentException ignored) {
        }
    }
}
