package com.example.othello.evaluation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** 評価前後でモデルが変化していないことをSHA-256で確認します。 */
public final class ModelHasher {
    public String sha256(Path file) {
        if (file == null) {
            return null;
        }
        try (InputStream input = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int length;
            while ((length = input.read(buffer)) >= 0) {
                digest.update(buffer, 0, length);
            }
            return "sha256:" + HexFormat.of().formatHex(digest.digest());
        } catch (IOException exception) {
            throw new ModelHashException("Could not read model file: " + file, exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public static final class ModelHashException extends RuntimeException {
        public ModelHashException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
