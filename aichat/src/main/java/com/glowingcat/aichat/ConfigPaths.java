/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

/**
 * Location and permissions of Glowing Cat configuration files.
 * <p>
 * All settings live in {@code ~/.config/glowingcat/}. The directory is created owner-only
 * (700) and every config file is written owner-only (600), since some of them hold API keys.
 * Files from older versions that sat directly in the home directory are moved here the first
 * time they are asked for.
 */
public final class ConfigPaths {

    private static final Set<PosixFilePermission> DIR_PERMS = PosixFilePermissions.fromString("rwx------");
    private static final Set<PosixFilePermission> FILE_PERMS = PosixFilePermissions.fromString("rw-------");

    private ConfigPaths() {}

    /** {@code ~/.config/glowingcat}, created (700) if missing. */
    public static synchronized Path configDir() {
        Path dir = Paths.get(System.getProperty("user.home"), ".config", "glowingcat");
        try {
            if (!Files.isDirectory(dir)) {
                Files.createDirectories(dir);
            }
            restrictDir(dir);
        } catch (IOException e) {
            // Callers fall back to failing reads/writes, as before
        }
        return dir;
    }

    /**
     * Path of a config file in {@link #configDir()}. If it does not exist yet but
     * {@code ~/legacyName} does, the legacy file is moved there first.
     */
    public static synchronized Path file(String name, String legacyName) {
        Path target = configDir().resolve(name);
        migrate(legacyName, target);
        if (Files.isRegularFile(target)) restrictFile(target);
        return target;
    }

    /**
     * Path of a config subdirectory in {@link #configDir()}, created (700) if missing. If it
     * does not exist yet but {@code ~/legacyName} does, the legacy directory is moved there.
     */
    public static synchronized Path dir(String name, String legacyName) {
        Path target = configDir().resolve(name);
        migrate(legacyName, target);
        try {
            Files.createDirectories(target);
            restrictDir(target);
            // Owner-only for the files directly inside (e.g. user-dictionary.txt)
            try (DirectoryStream<Path> files = Files.newDirectoryStream(target)) {
                for (Path f : files) {
                    if (Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS)) restrictFile(f);
                }
            }
        } catch (IOException e) {
            // ignore; callers handle missing directory
        }
        return target;
    }

    /** Writes text to a config file so that it is owner-only (600) from the moment it exists. */
    public static void writeString(Path path, String content) throws IOException {
        try (Writer w = newWriter(path)) {
            w.write(content);
        }
    }

    /** Opens a UTF-8 writer on a config file, creating it owner-only (600) and truncating it. */
    public static Writer newWriter(Path path) throws IOException {
        createRestricted(path);
        return Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    /** Creates the file with 600 permissions if missing, and resets them to 600 if it exists. */
    public static void createRestricted(Path path) throws IOException {
        if (Files.notExists(path)) {
            try {
                Files.createFile(path, PosixFilePermissions.asFileAttribute(FILE_PERMS));
            } catch (UnsupportedOperationException e) {
                Files.createFile(path); // non-POSIX file system (Windows)
            } catch (FileAlreadyExistsException e) {
                // created concurrently; permissions fixed below
            }
        }
        restrictFile(path);
    }

    private static void migrate(String legacyName, Path target) {
        if (legacyName == null || Files.exists(target)) return;
        Path legacy = Paths.get(System.getProperty("user.home"), legacyName);
        if (!Files.exists(legacy)) return;
        try {
            Files.move(legacy, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.move(legacy, target);
            } catch (IOException e2) {
                System.err.println("ConfigPaths: could not move " + legacy + " to " + target + ": " + e2.getMessage());
            }
        }
    }

    private static void restrictFile(Path path) {
        try {
            Files.setPosixFilePermissions(path, FILE_PERMS);
        } catch (UnsupportedOperationException | IOException e) {
            // non-POSIX file system or not owner; nothing more we can do
        }
    }

    private static void restrictDir(Path path) {
        try {
            Files.setPosixFilePermissions(path, DIR_PERMS);
        } catch (UnsupportedOperationException | IOException e) {
            // non-POSIX file system or not owner
        }
    }
}
