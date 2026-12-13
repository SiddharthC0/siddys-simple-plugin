
package org.siddharth.ssmp.issueResolver;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public final class IssueRepairer {

    // CUSTOMIZABLE MESSAGES

    private static final String DIRECTORY_CREATED =
            "Created missing directory: ";

    private static final String BACKUP_CREATED =
            "Created configuration backup: ";

    private static final String FILE_RESTORED =
            "Restored missing configuration: ";

    private final JavaPlugin plugin;

    public IssueRepairer(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean createDirectory(File directory) {
        if (directory == null) return false;

        if (directory.exists()) {
            return directory.isDirectory();
        }

        boolean created = directory.mkdirs();

        if (created) {
            plugin.getLogger().info(
                    DIRECTORY_CREATED + directory.getPath()
            );
        }

        return created || directory.isDirectory();
    }

    public boolean restoreMissingFile(
            File file,
            String defaultContents
    ) throws IOException {

        if (file == null || defaultContents == null) {
            return false;
        }

        if (file.exists()) {
            return false;
        }

        File parent = file.getParentFile();

        if (parent != null && !createDirectory(parent)) {
            return false;
        }

        Files.writeString(
                file.toPath(),
                defaultContents
        );

        plugin.getLogger().info(
                FILE_RESTORED + file.getName()
        );

        return true;
    }

    public File createBackup(File file) throws IOException {
        if (file == null || !file.isFile()) {
            return null;
        }

        File backup = new File(
                file.getParentFile(),
                file.getName() + ".backup-" + System.currentTimeMillis()
        );

        Files.copy(
                file.toPath(),
                backup.toPath(),
                StandardCopyOption.COPY_ATTRIBUTES
        );

        plugin.getLogger().info(
                BACKUP_CREATED + backup.getName()
        );

        return backup;
    }
}
