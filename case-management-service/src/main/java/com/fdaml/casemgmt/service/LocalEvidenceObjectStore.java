package com.fdaml.casemgmt.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Development-only storage on a private directory owned by the service user. */
public final class LocalEvidenceObjectStore implements EvidenceObjectStore {
    private static final Logger log = LoggerFactory.getLogger(LocalEvidenceObjectStore.class);
    private static final Pattern KEY = Pattern.compile(
            "evidence/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})");
    private static final Set<PosixFilePermission> PRIVATE_DIRECTORY =
            PosixFilePermissions.fromString("rwx------");
    private final Path root;

    public LocalEvidenceObjectStore(String configuredPath) {
        Path requested = configuredPath.isBlank()
                ? Path.of(System.getProperty("user.home"), ".fdaml-dev-evidence")
                : Path.of(configuredPath);
        if (!requested.isAbsolute() || requested.getParent() == null) {
            throw new IllegalStateException("Local evidence storage requires an absolute directory path");
        }
        try {
            Path parent = requested.normalize().getParent().toRealPath();
            root = parent.resolve(requested.normalize().getFileName());
            initialise(root, parent);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot initialise private local evidence storage", ex);
        }
    }

    private static void initialise(Path root, Path parent) throws IOException {
        FileStore store = Files.getFileStore(parent);
        boolean posix = store.supportsFileAttributeView("posix");
        boolean acl = store.supportsFileAttributeView("acl");
        if (!posix && !acl) throw new IOException("The filesystem cannot enforce private directory permissions");
        boolean created = false;
        try {
            if (Files.notExists(root, LinkOption.NOFOLLOW_LINKS)) {
                if (posix) {
                    Files.createDirectory(root, PosixFilePermissions.asFileAttribute(PRIVATE_DIRECTORY));
                } else {
                    Files.createDirectory(root);
                }
                created = true;
                if (!posix) {
                    AclFileAttributeView view = Files.getFileAttributeView(root, AclFileAttributeView.class,
                            LinkOption.NOFOLLOW_LINKS);
                    AclEntry ownerAccess = AclEntry.newBuilder().setType(AclEntryType.ALLOW)
                            .setPrincipal(view.getOwner()).setPermissions(EnumSet.allOf(AclEntryPermission.class))
                            .setFlags(AclEntryFlag.FILE_INHERIT, AclEntryFlag.DIRECTORY_INHERIT).build();
                    view.setAcl(List.of(ownerAccess));
                }
            }
            if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Local evidence directory is not a real directory");
            }
            UserPrincipal owner = Files.getOwner(root, LinkOption.NOFOLLOW_LINKS);
            UserPrincipal current = root.getFileSystem().getUserPrincipalLookupService()
                    .lookupPrincipalByName(System.getProperty("user.name"));
            if (!owner.equals(current)) throw new IOException("Local evidence directory has a different owner");
            if (posix) {
                Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(root, LinkOption.NOFOLLOW_LINKS);
                if (!PRIVATE_DIRECTORY.containsAll(permissions)) {
                    throw new IOException("Local evidence directory is accessible to other users");
                }
            } else {
                AclFileAttributeView view = Files.getFileAttributeView(root, AclFileAttributeView.class,
                        LinkOption.NOFOLLOW_LINKS);
                if (view.getAcl().stream().anyMatch(entry ->
                        entry.type() == AclEntryType.ALLOW && !entry.principal().equals(owner))) {
                    throw new IOException("Local evidence directory is accessible to other users");
                }
            }
            if (!Files.isReadable(root) || !Files.isWritable(root)) {
                throw new IOException("Local evidence directory is not accessible to the service");
            }
        } catch (IOException ex) {
            if (created) {
                try {
                    Files.delete(root);
                } catch (IOException cleanup) {
                    log.error("Failed to remove an unusable local evidence directory");
                }
            }
            throw ex;
        }
    }

    @Override
    public void put(String key, byte[] bytes) {
        Path file = resolve(key);
        boolean created = false;
        try (FileChannel channel = FileChannel.open(file, Set.of(StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS))) {
            created = true;
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) channel.write(buffer);
            channel.force(true);
        } catch (IOException ex) {
            if (created) {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException cleanup) {
                    log.error("Failed to remove an incomplete local evidence file");
                }
            }
            throw unavailable("write", ex);
        }
    }

    @Override
    public byte[] get(String key, int maxBytes) {
        Path file = resolve(key);
        if (maxBytes < 0 || maxBytes == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid evidence read limit");
        }
        try (var stream = Files.newInputStream(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            return stream.readNBytes(maxBytes + 1);
        } catch (IOException ex) {
            throw unavailable("read", ex);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException ex) {
            throw unavailable("cleanup", ex);
        }
    }

    private Path resolve(String key) {
        var matcher = KEY.matcher(key);
        if (!matcher.matches()) throw new IllegalArgumentException("Invalid evidence storage key");
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
        return root.resolve(matcher.group(1) + ".bin");
    }

    private static ApiException unavailable(String operation, IOException ex) {
        log.warn("Local evidence storage {} failed: {}", operation, ex.getClass().getSimpleName());
        return new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
    }
}
