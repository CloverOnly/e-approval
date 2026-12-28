package com.company.approval.file;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(@Value("${app.storage-dir}") Path root) throws IOException {
        this.root = root.toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    @Override
    public String save(byte[] content, String extension) {
        // 사용자가 붙인 파일 이름은 경로로 악용될 수 있어 쓰지 않는다
        String name = UUID.randomUUID() + "." + extension;
        try {
            Files.write(root.resolve(name), content, StandardOpenOption.CREATE_NEW);
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public byte[] read(String storedName) {
        if (!storedName.matches("[0-9a-f-]{36}\\.[a-z]{3,4}")) {
            throw new IllegalArgumentException("저장 이름이 올바르지 않습니다.");
        }
        try {
            return Files.readAllBytes(root.resolve(storedName));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
