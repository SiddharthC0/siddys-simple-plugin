package org.siddharth.ssmp.mechanics;

import org.siddharth.ssmp.SiddysSimplePlugin;

import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;

import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.PluginManager;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public class PlayerSetupSystem implements Listener {

    private static final int ITERATIONS = 310_000;
    private static final int SALT_LENGTH = 16;
    private static final int HASH_LENGTH = 32;

    private static final Key SUBMIT_KEY = Key.key("ssmp:player_setup/submit");
    private static final Key ONBOARDING_WELCOME = Key.key("ssmp:onboarding/welcome");
    private static final Key ONBOARDING_NICKNAME = Key.key("ssmp:onboarding/nickname");
    private static final Key ONBOARDING_SECURITY = Key.key("ssmp:onboarding/security");
    private static final Key ONBOARDING_PREFERENCES = Key.key("ssmp:onboarding/preferences");
    private static final Key FORGOT_PASSWORD_KEY = Key.key("ssmp:player_setup/forgot_password");
    private static final Key RECOVERY_SUBMIT_KEY = Key.key("ssmp:player_setup/recovery_submit");
    private static final Key PASSWORD_RESET_KEY = Key.key("ssmp:player_setup/password_reset");
    private static final Key CANCEL_KEY = Key.key("ssmp:player_setup/cancel");
    private static final Key RECOVERY_BACK_KEY = Key.key("ssmp:player_setup/recovery_back");
    private final SiddysSimplePlugin plugin;

    private final Path folder;
    private final Path passwordsFile;
    private final Path configFile;
    private final Path onboardingFile;
    private final Path securityAnswersFile;
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<UUID, LoginSession> sessions = new ConcurrentHashMap<>();
    private final Set<UUID> onboardingCompleted = ConcurrentHashMap.newKeySet();
    private Semaphore connectionLimit;
    private YamlConfiguration config;
    private volatile boolean shuttingDown;
    private enum SessionType {REGISTER, LOGIN}

    private static class LoginSession {
        private final PlayerConfigurationConnection connection;
        private final CompletableFuture<Boolean> result;
        private final SessionType type;
        private int attempts;
        private boolean cancelled;
        private LoginSession(PlayerConfigurationConnection connection, CompletableFuture<Boolean> result, SessionType type) {
            this.connection = connection;
            this.result = result;
            this.type = type;
        }
    }

    public PlayerSetupSystem(SiddysSimplePlugin plugin) {
        this.plugin = plugin;

        this.folder = plugin.getDataFolder().toPath()
                .resolve("player-setup");

        this.passwordsFile = folder.resolve("passwords.txt");
        this.configFile = folder.resolve("config.yml");
        this.onboardingFile = folder.resolve("onboarding.txt");
        this.securityAnswersFile = folder.resolve("security-answers.txt");

        try {
            Files.createDirectories(folder);

            createFile(passwordsFile);
            createFile(onboardingFile);
            createFile(securityAnswersFile);

            loadCompletedOnboarding();
            createConfig();

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not initialize Player Setup storage.",
                    exception
            );
        }
    }

    private void createFile(Path path) throws IOException {
        if (!Files.exists(path)) {
            Files.createFile(path);
        }
    }

    private void loadCompletedOnboarding() throws IOException {
        onboardingCompleted.clear();

        for (String line : Files.readAllLines(onboardingFile)) {
            try {
                String value = line.trim();

                if (!value.isEmpty()) {
                    onboardingCompleted.add(UUID.fromString(value));
                }
            } catch (IllegalArgumentException ignored) {
                // Ignore invalid entries.
            }
        }
    }

    // --------------------------------------------------
    // INITIALIZATION
    // --------------------------------------------------

    public void registerListeners() {
        if (shuttingDown) {
            return;
        }

        int maximum = Math.max(
                1,
                config.getInt("authentication.max-concurrent", 20)
        );

        if (connectionLimit == null) {
            connectionLimit = new Semaphore(maximum);
        }

        PluginManager manager = Bukkit.getPluginManager();
        manager.registerEvents(this, plugin);
    }

    public void shutdown() {
        shuttingDown = true;

        for (LoginSession session : sessions.values()) {
            session.result.complete(false);
        }

        sessions.clear();
    }

    // --------------------------------------------------
    // CONFIGURATION
    // --------------------------------------------------

    private void createConfig() throws IOException {
        YamlConfiguration defaults = new YamlConfiguration();

        // Authentication
        defaults.set("authentication.enabled", true);
        defaults.set("authentication.timeout-seconds", 120);
        defaults.set("authentication.max-attempts", 5);
        defaults.set("authentication.max-concurrent", 20);

        // Password requirements
        defaults.set("password.min-length", 8);
        defaults.set("password.max-length", 128);

        // Registration dialog
        defaults.set("dialogs.register.title", "Create your password");
        defaults.set(
                "dialogs.register.description",
                "Create a password to protect your account."
        );
        defaults.set("dialogs.register.password-label", "Password");
        defaults.set("dialogs.register.confirm-label", "Confirm password");
        defaults.set("dialogs.register.button", "Register");

        // Login dialog
        defaults.set("dialogs.login.title", "Account authentication");
        defaults.set(
                "dialogs.login.description",
                "Enter your password to access this server."
        );
        defaults.set("dialogs.login.password-label", "Password");
        defaults.set("dialogs.login.button", "Login");

        // Messages
        defaults.set(
                "messages.password-mismatch",
                "Your passwords do not match."
        );
        defaults.set(
                "messages.password-too-short",
                "Your password does not meet the requirements."
        );
        defaults.set(
                "messages.incorrect-password",
                "Incorrect password. Attempts remaining: %remaining%"
        );
        defaults.set(
                "messages.connection-limit",
                "The server is currently handling too many authentication requests."
        );
        defaults.set(
                "messages.timeout",
                "Authentication timed out."
        );

        // Onboarding
        defaults.set("onboarding.enabled", true);

        defaults.set("onboarding.welcome.title", "Welcome to the server!");
        defaults.set(
                "onboarding.welcome.description",
                "Let's get your account ready."
        );
        defaults.set("onboarding.welcome.button", "Continue");

        defaults.set("onboarding.nickname.title", "Choose your nickname");
        defaults.set(
                "onboarding.nickname.description",
                "Choose how other players will see you."
        );
        defaults.set("onboarding.nickname.label", "Nickname");
        defaults.set("onboarding.nickname.button", "Save nickname");

        // Security questions
        defaults.set("onboarding.security.enabled", true);
        defaults.set("onboarding.security.title", "Security questions");
        defaults.set(
                "onboarding.security.description",
                "Set up three security answers for account recovery."
        );
        defaults.set("onboarding.security.button", "Save answers");
        defaults.set("onboarding.security.max-answer-length", 128);

        defaults.set(
                "onboarding.security.questions",
                List.of(
                        "What was the name of your first pet?",
                        "What is the name of your favourite teacher?",
                        "What city were you born in?"
                )
        );

        // Preferences
        defaults.set("onboarding.preferences.enabled", true);
        defaults.set("onboarding.preferences.title", "Your preferences");
        defaults.set(
                "onboarding.preferences.description",
                "Choose which notifications and chat features you want."
        );
        defaults.set("onboarding.preferences.button", "Finish setup");

        defaults.set(
                "onboarding.preferences.chat-pings",
                "Enable chat pings"
        );
        defaults.set(
                "onboarding.preferences.chat-ping-notifications",
                "Enable chat ping notifications"
        );
        defaults.set(
                "onboarding.preferences.chat-sounds",
                "Enable chat sounds"
        );

        if (Files.exists(configFile)) {
            config = YamlConfiguration.loadConfiguration(configFile.toFile());
        } else {
            config = new YamlConfiguration();
        }

        // Add missing defaults without overwriting existing settings.
        for (Map.Entry<String, Object> entry :
                defaults.getValues(true).entrySet()) {

            if (!config.contains(entry.getKey())) {
                config.set(entry.getKey(), entry.getValue());
            }
        }

        config.save(configFile.toFile());
    }

    public YamlConfiguration getConfig() {
        return config;
    }

    public void reload() throws IOException {
        createConfig();
    }

    // --------------------------------------------------
    // CONNECTION AUTHENTICATION
    // --------------------------------------------------

    @EventHandler
    public void onPlayerConfigure(AsyncPlayerConnectionConfigureEvent event) {

        if (shuttingDown ||
                !config.getBoolean("authentication.enabled", true)) {
            return;
        }

        PlayerConfigurationConnection connection = event.getConnection();
        UUID uuid = connection.getProfile().getId();

        if (uuid == null) {
            connection.disconnect(Component.text("Invalid player profile."));
            return;
        }

        if (connectionLimit == null || !connectionLimit.tryAcquire()) {
            connection.disconnect(Component.text(
                    config.getString(
                            "messages.connection-limit",
                            "Too many authentication requests."
                    )
            ));
            return;
        }

        CompletableFuture<Boolean> result = new CompletableFuture<>();

        SessionType type;

        try {
            type = hasPassword(uuid)
                    ? SessionType.LOGIN
                    : SessionType.REGISTER;

        } catch (RuntimeException exception) {
            connectionLimit.release();

            plugin.reportException(
                    "Player Setup authentication lookup",
                    exception
            );

            connection.disconnect(Component.text(
                    "Authentication storage is unavailable."
            ));

            return;
        }

        LoginSession session = new LoginSession(
                connection,
                result,
                type
        );

        if (sessions.putIfAbsent(uuid, session) != null) {
            connectionLimit.release();

            connection.disconnect(Component.text(
                    "An authentication session already exists."
            ));

            return;
        }

        int timeout = Math.max(
                15,
                config.getInt("authentication.timeout-seconds", 120)
        );

        result.completeOnTimeout(false, timeout, TimeUnit.SECONDS);

        try {
            showAuthenticationDialog(uuid, session, null);

            boolean authenticated = result.join();

            connection.getAudience().closeDialog();

            if (!authenticated) {
                connection.disconnect(Component.text(
                        session.cancelled
                                ? "Authentication cancelled."
                                : config.getString(
                                "messages.timeout",
                                "Authentication failed or timed out."
                        )
                ));
            }

        } catch (Exception exception) {
            plugin.reportException(
                    "Player Setup authentication",
                    exception
            );

            connection.disconnect(Component.text(
                    "Authentication could not be completed."
            ));

        } finally {
            sessions.remove(uuid, session);
            connectionLimit.release();
        }
    }

    // --------------------------------------------------
    // AUTHENTICATION DIALOGS
    // --------------------------------------------------

    private void showAuthenticationDialog(
            UUID uuid,
            LoginSession session,
            String error
    ) {
        boolean registration = session.type == SessionType.REGISTER;

        String title = config.getString(
                registration
                        ? "dialogs.register.title"
                        : "dialogs.login.title"
        );

        String description = config.getString(
                registration
                        ? "dialogs.register.description"
                        : "dialogs.login.description"
        );

        String passwordLabel = config.getString(
                registration
                        ? "dialogs.register.password-label"
                        : "dialogs.login.password-label"
        );

        List<DialogBody> body = new ArrayList<>();

        body.add(DialogBody.plainMessage(Component.text(description)));

        if (error != null && !error.isEmpty()) {
            body.add(DialogBody.plainMessage(Component.text(error)));
        }

        List<DialogInput> inputs;

        if (registration) {
            inputs = List.of(
                    DialogInput.text(
                                    "password",
                                    Component.text(passwordLabel)
                            ).maxLength(config.getInt("password.max-length", 128))
                            .width(300)
                            .build(),

                    DialogInput.text(
                                    "confirm",
                                    Component.text(config.getString(
                                            "dialogs.register.confirm-label",
                                            "Confirm password"
                                    ))
                            ).maxLength(config.getInt("password.max-length", 128))
                            .width(300)
                            .build()
            );
        } else {
            inputs = List.of(
                    DialogInput.text(
                                    "password",
                                    Component.text(passwordLabel)
                            ).maxLength(config.getInt("password.max-length", 128))
                            .width(300)
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();

        buttons.add(ActionButton.builder(Component.text(
                        config.getString(
                                registration
                                        ? "dialogs.register.button"
                                        : "dialogs.login.button"
                        )
                ))
                .action(DialogAction.customClick(SUBMIT_KEY, null))
                .build());

        if (!registration) {
            buttons.add(ActionButton.builder(
                            Component.text("Forgot Password?")
                    )
                    .action(DialogAction.customClick(FORGOT_PASSWORD_KEY, null))
                    .build());
        }

        buttons.add(ActionButton.builder(Component.text("Cancel"))
                .action(DialogAction.customClick(CANCEL_KEY, null))
                .build());

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text(title))
                        .canCloseWithEscape(false)
                        .body(body)
                        .inputs(inputs)
                        .build()
                )
                .type(DialogType.multiAction(buttons, null, 2))
        );

        session.connection.getAudience().showDialog(dialog);
    }

    private void showRecoveryQuestions(
            UUID uuid,
            LoginSession session,
            String error
    ) {
        if (!hasSecurityAnswers(uuid)) {
            showRecoveryUnavailable(session);
            return;
        }

        List<String> questions = getSecurityQuestions();

        List<DialogBody> body = new ArrayList<>();

        body.add(DialogBody.plainMessage(
                Component.text("Answer your three security questions to reset your password.")
        ));

        if (error != null) {
            body.add(DialogBody.plainMessage(Component.text(error)));
        }

        int maximum = config.getInt(
                "onboarding.security.max-answer-length",
                128
        );

        List<DialogInput> inputs = List.of(
                DialogInput.text("recovery1", Component.text(questions.get(0)))
                        .maxLength(maximum).width(300).build(),

                DialogInput.text("recovery2", Component.text(questions.get(1)))
                        .maxLength(maximum).width(300).build(),

                DialogInput.text("recovery3", Component.text(questions.get(2)))
                        .maxLength(maximum).width(300).build()
        );

        List<ActionButton> buttons = List.of(
                ActionButton.builder(Component.text("Verify Answers"))
                        .action(DialogAction.customClick(RECOVERY_SUBMIT_KEY, null))
                        .build(),

                ActionButton.builder(Component.text("Back to Login"))
                        .action(DialogAction.customClick(RECOVERY_BACK_KEY, null))
                        .build(),

                ActionButton.builder(Component.text("Cancel"))
                        .action(DialogAction.customClick(CANCEL_KEY, null))
                        .build()
        );

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text("Account Recovery"))
                        .canCloseWithEscape(false)
                        .body(body)
                        .inputs(inputs)
                        .build()
                )
                .type(DialogType.multiAction(buttons, null, 2))
        );

        session.connection.getAudience().showDialog(dialog);
    }

    private void showRecoveryUnavailable(LoginSession session) {
        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text("Recovery Unavailable"))
                        .canCloseWithEscape(false)
                        .body(List.of(
                                DialogBody.plainMessage(Component.text(
                                        "No security answers are registered for this account. "
                                                + "Please contact a server administrator."
                                ))
                        ))
                        .build()
                )
                .type(DialogType.multiAction(
                        List.of(
                                ActionButton.builder(Component.text("Back to Login"))
                                        .action(DialogAction.customClick(
                                                RECOVERY_BACK_KEY, null
                                        ))
                                        .build(),

                                ActionButton.builder(Component.text("Cancel"))
                                        .action(DialogAction.customClick(
                                                CANCEL_KEY, null
                                        ))
                                        .build()
                        ),
                        null,
                        2
                ))
        );

        session.connection.getAudience().showDialog(dialog);
    }

    private synchronized boolean verifySecurityAnswers(
            UUID uuid,
            String[] answers
    ) {
        if (uuid == null || answers == null || answers.length != 3) {
            return false;
        }

        try {
            String[] stored = new String[3];

            for (String line : Files.readAllLines(securityAnswersFile)) {
                String[] parts = line.split(":", 3);

                if (parts.length != 3 || !parts[0].equals(uuid.toString())) {
                    continue;
                }

                try {
                    int index = Integer.parseInt(parts[1]);

                    if (index >= 0 && index < 3) {
                        stored[index] = parts[2];
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore invalid entries.
                }
            }

            boolean valid = true;

            for (int i = 0; i < 3; i++) {
                if (stored[i] == null || answers[i] == null
                        || answers[i].trim().isEmpty()) {
                    valid = false;
                    continue;
                }

                char[] answer = answers[i]
                        .trim()
                        .toLowerCase(Locale.ROOT)
                        .toCharArray();

                try {
                    valid &= verifyHash(stored[i], answer);
                } finally {
                    Arrays.fill(answer, '\0');
                }
            }

            return valid;

        } catch (Exception exception) {
            plugin.reportException(
                    "Player Setup security answer verification",
                    exception
            );

            return false;
        }
    }

    private void showPasswordResetDialog(
            LoginSession session,
            String error
    ) {
        List<DialogBody> body = new ArrayList<>();

        body.add(DialogBody.plainMessage(
                Component.text("Create your new account password.")
        ));

        if (error != null) {
            body.add(DialogBody.plainMessage(Component.text(error)));
        }

        int maximum = config.getInt("password.max-length", 128);

        List<DialogInput> inputs = List.of(
                DialogInput.text("new_password", Component.text("New password"))
                        .maxLength(maximum).width(300).build(),

                DialogInput.text("new_confirm", Component.text("Confirm password"))
                        .maxLength(maximum).width(300).build()
        );

        List<ActionButton> buttons = List.of(
                ActionButton.builder(Component.text("Reset Password"))
                        .action(DialogAction.customClick(PASSWORD_RESET_KEY, null))
                        .build(),

                ActionButton.builder(Component.text("Cancel"))
                        .action(DialogAction.customClick(CANCEL_KEY, null))
                        .build()
        );

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text("Reset Password"))
                        .canCloseWithEscape(false)
                        .body(body)
                        .inputs(inputs)
                        .build()
                )
                .type(DialogType.multiAction(buttons, null, 2))
        );

        session.connection.getAudience().showDialog(dialog);
    }

    public synchronized boolean resetPassword(
            UUID uuid,
            char[] password
    ) {
        if (uuid == null || password == null) {
            return false;
        }

        Path temporaryFile = passwordsFile.resolveSibling("passwords.tmp");

        try {
            String encoded = hashPassword(password);

            List<String> lines = Files.readAllLines(passwordsFile);
            boolean replaced = false;

            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith(uuid + ":")) {
                    lines.set(i, uuid + ":" + encoded);
                    replaced = true;
                    break;
                }
            }

            if (!replaced) {
                return false;
            }

            Files.write(
                    temporaryFile,
                    lines,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );

            try {
                Files.move(
                        temporaryFile,
                        passwordsFile,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE
                );
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(
                        temporaryFile,
                        passwordsFile,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING
                );
            }

            return true;

        } catch (Exception exception) {
            plugin.reportException(
                    "Player Setup password reset",
                    exception
            );

            return false;

        } finally {
            Arrays.fill(password, '\0');

            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException ignored) {
                // Temporary file cleanup.
            }
        }
    }

    @EventHandler
    public void onDialogSubmit(PlayerCustomClickEvent event) {

        Key identifier = event.getIdentifier();

        if (!identifier.equals(SUBMIT_KEY)
                && !identifier.equals(FORGOT_PASSWORD_KEY)
                && !identifier.equals(RECOVERY_SUBMIT_KEY)
                && !identifier.equals(PASSWORD_RESET_KEY)
                && !identifier.equals(CANCEL_KEY)
                && !identifier.equals(RECOVERY_BACK_KEY)) {
            return;
        }

        if (!(event.getCommonConnection()
                instanceof PlayerConfigurationConnection connection)) {
            return;
        }

        UUID uuid = connection.getProfile().getId();

        if (uuid == null) return;

        LoginSession session = sessions.get(uuid);

        if (session == null || session.result.isDone()) return;

        // Cancel authentication.
        if (identifier.equals(CANCEL_KEY)) {
            session.cancelled = true;
            session.result.complete(false);
            return;
        }

        // Return to login.
        if (identifier.equals(RECOVERY_BACK_KEY)) {
            showAuthenticationDialog(uuid, session, null);
            return;
        }

        // Open account recovery.
        if (identifier.equals(FORGOT_PASSWORD_KEY)) {
            if (session.type == SessionType.LOGIN) {
                showRecoveryQuestions(uuid, session, null);
            }
            return;
        }

        DialogResponseView view = event.getDialogResponseView();

        if (view == null) return;

        // Normal registration/login.
        if (identifier.equals(SUBMIT_KEY)) {
            String password = view.getText("password");

            if (password == null || password.isEmpty()) {
                showAuthenticationDialog(
                        uuid, session, "Please enter a password."
                );
                return;
            }

            if (session.type == SessionType.REGISTER) {
                handleRegistration(uuid, session, view, password);
            } else {
                handleLogin(uuid, session, password);
            }

            return;
        }

        // Security answer verification.
        if (identifier.equals(RECOVERY_SUBMIT_KEY)) {

            String[] answers = {
                    view.getText("recovery1"),
                    view.getText("recovery2"),
                    view.getText("recovery3")
            };

            if (!verifySecurityAnswers(uuid, answers)) {
                session.attempts++;

                int maximum = Math.max(
                        1,
                        config.getInt("authentication.max-attempts", 5)
                );

                if (session.attempts >= maximum) {
                    session.result.complete(false);
                    return;
                }

                showRecoveryQuestions(
                        uuid,
                        session,
                        "Incorrect answers. Attempts remaining: "
                                + (maximum - session.attempts)
                );

                return;
            }

            showPasswordResetDialog(session, null);
            return;
        }

        // New password submission.
        if (identifier.equals(PASSWORD_RESET_KEY)) {

            String password = view.getText("new_password");
            String confirmation = view.getText("new_confirm");

            if (password == null || confirmation == null
                    || !password.equals(confirmation)) {
                showPasswordResetDialog(
                        session,
                        "Your passwords do not match."
                );
                return;
            }

            int minimum = config.getInt("password.min-length", 8);
            int maximum = config.getInt("password.max-length", 128);

            if (password.length() < minimum
                    || password.length() > maximum) {
                showPasswordResetDialog(
                        session,
                        "Your password does not meet the requirements."
                );
                return;
            }

            boolean reset = resetPassword(
                    uuid,
                    password.toCharArray()
            );

            if (reset) {
                session.result.complete(true);
            } else {
                showPasswordResetDialog(
                        session,
                        "Could not reset your password. Please try again."
                );
            }
        }
    }

    private void handleRegistration(
            UUID uuid,
            LoginSession session,
            DialogResponseView view,
            String password
    ) {
        String confirmation = view.getText("confirm");

        if (confirmation == null || !password.equals(confirmation)) {
            showAuthenticationDialog(
                    uuid,
                    session,
                    config.getString(
                            "messages.password-mismatch",
                            "Your passwords do not match."
                    )
            );
            return;
        }

        int minimum = config.getInt("password.min-length", 8);
        int maximum = config.getInt("password.max-length", 128);

        if (password.length() < minimum || password.length() > maximum) {
            showAuthenticationDialog(
                    uuid,
                    session,
                    config.getString(
                            "messages.password-too-short",
                            "Your password does not meet the requirements."
                    )
            );
            return;
        }

        boolean created = createPassword(
                uuid,
                password.toCharArray()
        );

        session.result.complete(created);
    }

    private void handleLogin(
            UUID uuid,
            LoginSession session,
            String password
    ) {
        boolean valid = verifyPassword(
                uuid,
                password.toCharArray()
        );

        if (valid) {
            session.result.complete(true);
            return;
        }

        session.attempts++;

        int maximum = Math.max(
                1,
                config.getInt("authentication.max-attempts", 5)
        );

        int remaining = maximum - session.attempts;

        if (remaining <= 0) {
            session.result.complete(false);
            return;
        }

        String message = config.getString(
                "messages.incorrect-password",
                "Incorrect password. Attempts remaining: %remaining%"
        ).replace("%remaining%", String.valueOf(remaining));

        showAuthenticationDialog(uuid, session, message);
    }

    @EventHandler
    public void onConnectionClose(PlayerConnectionCloseEvent event) {
        LoginSession session = sessions.remove(
                event.getPlayerUniqueId()
        );

        if (session != null) {
            session.result.complete(false);
        }
    }

    // --------------------------------------------------
    // PASSWORD STORAGE
    // --------------------------------------------------

    public synchronized boolean hasPassword(UUID uuid) {
        if (uuid == null) {
            return false;
        }

        try {
            return readPasswordHash(uuid) != null;

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not read password storage.",
                    exception
            );
        }
    }

    public synchronized boolean createPassword(
            UUID uuid,
            char[] password
    ) {
        if (uuid == null || password == null) {
            return false;
        }

        try {
            if (readPasswordHash(uuid) != null) {
                return false;
            }

            String encoded = hashPassword(password);

            Files.writeString(
                    passwordsFile,
                    uuid + ":" + encoded + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND
            );

            return true;

        } catch (IOException | GeneralSecurityException exception) {
            plugin.reportException(
                    "Player Setup password creation",
                    exception
            );

            return false;

        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public synchronized boolean verifyPassword(
            UUID uuid,
            char[] password
    ) {
        if (uuid == null || password == null) {
            return false;
        }

        try {
            String stored = readPasswordHash(uuid);

            if (stored == null) {
                return false;
            }

            return verifyHash(stored, password);

        } catch (GeneralSecurityException |
                 IllegalArgumentException |
                 IOException exception) {

            plugin.reportException(
                    "Player Setup password verification",
                    exception
            );

            return false;

        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private String readPasswordHash(UUID uuid) throws IOException {

        if (!Files.exists(passwordsFile)) {
            return null;
        }

        for (String line : Files.readAllLines(passwordsFile)) {
            String[] parts = line.split(":", 2);

            if (parts.length == 2 &&
                    parts[0].equals(uuid.toString())) {
                return parts[1];
            }
        }

        return null;
    }

    // --------------------------------------------------
    // HASHING
    // --------------------------------------------------

    private String hashPassword(char[] password)
            throws GeneralSecurityException {

        byte[] salt = new byte[SALT_LENGTH];
        random.nextBytes(salt);

        PBEKeySpec spec = new PBEKeySpec(
                password,
                salt,
                ITERATIONS,
                HASH_LENGTH * 8
        );

        try {
            byte[] hash = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();

            return ITERATIONS + "$"
                    + Base64.getEncoder().encodeToString(salt) + "$"
                    + Base64.getEncoder().encodeToString(hash);

        } finally {
            spec.clearPassword();
        }
    }

    private boolean verifyHash(
            String stored,
            char[] password
    ) throws GeneralSecurityException {

        String[] parts = stored.split("\\$", -1);

        if (parts.length != 3) {
            return false;
        }

        int iterations;

        try {
            iterations = Integer.parseInt(parts[0]);
        } catch (NumberFormatException exception) {
            return false;
        }

        if (iterations < 100_000 || iterations > 1_000_000) {
            return false;
        }

        byte[] salt;
        byte[] expected;

        try {
            salt = Base64.getDecoder().decode(parts[1]);
            expected = Base64.getDecoder().decode(parts[2]);
        } catch (IllegalArgumentException exception) {
            return false;
        }

        if (salt.length != SALT_LENGTH ||
                expected.length != HASH_LENGTH) {
            return false;
        }

        PBEKeySpec spec = new PBEKeySpec(
                password,
                salt,
                iterations,
                expected.length * 8
        );

        try {
            byte[] actual = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();

            return MessageDigest.isEqual(expected, actual);

        } finally {
            spec.clearPassword();
        }
    }

    // --------------------------------------------------
    // ONBOARDING ENTRY
    // --------------------------------------------------

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {

        Player player = event.getPlayer();

        if (!config.getBoolean("onboarding.enabled", true)) {
            return;
        }

        UUID uuid = player.getUniqueId();

        if (onboardingCompleted.contains(uuid)) {
            return;
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() &&
                    !onboardingCompleted.contains(uuid)) {
                showWelcome(player);
            }
        }, 20L);
    }

    // --------------------------------------------------
    // WELCOME
    // --------------------------------------------------

    private void showWelcome(Player player) {

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text(
                                        config.getString(
                                                "onboarding.welcome.title",
                                                "Welcome to the server!"
                                        )
                                ))
                                .canCloseWithEscape(false)
                                .body(List.of(
                                        DialogBody.plainMessage(Component.text(
                                                config.getString(
                                                        "onboarding.welcome.description",
                                                        "Let's get your account ready."
                                                )
                                        ))
                                ))
                                .build()
                )
                .type(DialogType.notice(
                        ActionButton.builder(Component.text(
                                        config.getString(
                                                "onboarding.welcome.button",
                                                "Continue"
                                        )
                                ))
                                .action(DialogAction.customClick(
                                        ONBOARDING_WELCOME,
                                        null
                                ))
                                .build()
                ))
        );

        player.showDialog(dialog);
    }

    // --------------------------------------------------
    // NICKNAME
    // --------------------------------------------------

    private void showNickname(Player player, String error) {

        String description = error == null
                ? config.getString(
                "onboarding.nickname.description",
                "Choose how other players will see you."
        )
                : error;

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text(
                                        config.getString(
                                                "onboarding.nickname.title",
                                                "Choose your nickname"
                                        )
                                ))
                                .canCloseWithEscape(false)
                                .body(List.of(
                                        DialogBody.plainMessage(
                                                Component.text(description)
                                        )
                                ))
                                .inputs(List.of(
                                        DialogInput.text(
                                                        "nickname",
                                                        Component.text(
                                                                config.getString(
                                                                        "onboarding.nickname.label",
                                                                        "Nickname"
                                                                )
                                                        )
                                                )
                                                .maxLength(16)
                                                .width(300)
                                                .build()
                                ))
                                .build()
                )
                .type(DialogType.notice(
                        ActionButton.builder(Component.text(
                                        config.getString(
                                                "onboarding.nickname.button",
                                                "Save nickname"
                                        )
                                ))
                                .action(DialogAction.customClick(
                                        ONBOARDING_NICKNAME,
                                        null
                                ))
                                .build()
                ))
        );

        player.showDialog(dialog);
    }

    // --------------------------------------------------
    // SECURITY QUESTIONS
    // --------------------------------------------------

    private List<String> getSecurityQuestions() {

        List<String> questions = new ArrayList<>(
                config.getStringList("onboarding.security.questions")
        );

        List<String> fallback = List.of(
                "What was the name of your first pet?",
                "What is the name of your favourite teacher?",
                "What city were you born in?"
        );

        while (questions.size() < 3) {
            questions.add(fallback.get(questions.size()));
        }

        return questions.subList(0, 3);
    }

    private void showSecurityQuestions(Player player, String error) {

        if (!config.getBoolean("onboarding.security.enabled", true)) {
            showPreferences(player, null);
            return;
        }

        List<String> questions = getSecurityQuestions();

        String description = error == null
                ? config.getString(
                "onboarding.security.description",
                "Set up three security answers for account recovery."
        )
                : error;

        int maximum = Math.max(
                1,
                config.getInt(
                        "onboarding.security.max-answer-length",
                        128
                )
        );

        List<DialogInput> inputs = List.of(
                DialogInput.text(
                                "answer1",
                                Component.text(questions.get(0))
                        )
                        .maxLength(maximum)
                        .width(300)
                        .build(),

                DialogInput.text(
                                "answer2",
                                Component.text(questions.get(1))
                        )
                        .maxLength(maximum)
                        .width(300)
                        .build(),

                DialogInput.text(
                                "answer3",
                                Component.text(questions.get(2))
                        )
                        .maxLength(maximum)
                        .width(300)
                        .build()
        );

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text(
                                        config.getString(
                                                "onboarding.security.title",
                                                "Security questions"
                                        )
                                ))
                                .canCloseWithEscape(false)
                                .body(List.of(
                                        DialogBody.plainMessage(
                                                Component.text(description)
                                        )
                                ))
                                .inputs(inputs)
                                .build()
                )
                .type(DialogType.notice(
                        ActionButton.builder(Component.text(
                                        config.getString(
                                                "onboarding.security.button",
                                                "Save answers"
                                        )
                                ))
                                .action(DialogAction.customClick(
                                        ONBOARDING_SECURITY,
                                        null
                                ))
                                .build()
                ))
        );

        player.showDialog(dialog);
    }

    private synchronized boolean hasSecurityAnswers(UUID uuid) {

        try {
            Set<Integer> indexes = new HashSet<>();

            for (String line : Files.readAllLines(securityAnswersFile)) {
                String[] parts = line.split(":", 3);

                if (parts.length != 3 ||
                        !parts[0].equals(uuid.toString())) {
                    continue;
                }

                try {
                    indexes.add(Integer.parseInt(parts[1]));
                } catch (NumberFormatException ignored) {
                    // Ignore invalid entries.
                }
            }

            return indexes.containsAll(Set.of(0, 1, 2));

        } catch (IOException exception) {
            plugin.reportException(
                    "Player Setup security answer lookup",
                    exception
            );

            return false;
        }
    }

    private synchronized boolean saveSecurityAnswers(
            UUID uuid,
            String[] answers
    ) {

        if (uuid == null || answers == null || answers.length != 3) {
            return false;
        }

        List<String> encodedAnswers = new ArrayList<>();

        try {
            for (int i = 0; i < answers.length; i++) {

                String normalized = answers[i]
                        .trim()
                        .toLowerCase(Locale.ROOT);

                if (normalized.isEmpty()) {
                    return false;
                }

                char[] answer = normalized.toCharArray();

                try {
                    encodedAnswers.add(
                            uuid + ":" + i + ":" + hashPassword(answer)
                    );
                } finally {
                    Arrays.fill(answer, '\0');
                }
            }

            // Replace any incomplete previous entries for this UUID.
            List<String> existing = new ArrayList<>();

            for (String line : Files.readAllLines(securityAnswersFile)) {
                String[] parts = line.split(":", 3);

                if (parts.length == 0 ||
                        !parts[0].equals(uuid.toString())) {
                    existing.add(line);
                }
            }

            existing.addAll(encodedAnswers);

            Files.write(
                    securityAnswersFile,
                    existing,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );

            return true;

        } catch (IOException | GeneralSecurityException exception) {
            plugin.reportException(
                    "Player Setup security answer creation",
                    exception
            );

            return false;
        }
    }

    // --------------------------------------------------
    // PREFERENCES
    // --------------------------------------------------

    private void showPreferences(Player player, String error) {

        if (!config.getBoolean(
                "onboarding.preferences.enabled",
                true
        )) {
            completeOnboarding(player);
            return;
        }

        String description = error == null
                ? config.getString(
                "onboarding.preferences.description",
                "Choose which notifications and chat features you want."
        )
                : error;

        Dialog dialog = Dialog.create(builder -> builder
                .empty()
                .base(DialogBase.builder(Component.text(
                                        config.getString(
                                                "onboarding.preferences.title",
                                                "Your preferences"
                                        )
                                ))
                                .canCloseWithEscape(false)
                                .body(List.of(
                                        DialogBody.plainMessage(
                                                Component.text(description)
                                        )
                                ))
                                .inputs(List.of(
                                        DialogInput.bool(
                                                "chat_pings",
                                                Component.text(config.getString(
                                                        "onboarding.preferences.chat-pings",
                                                        "Enable chat pings"
                                                )),
                                                true,
                                                "Enabled",
                                                "Disabled"
                                        ),

                                        DialogInput.bool(
                                                "chat_ping_notifications",
                                                Component.text(config.getString(
                                                        "onboarding.preferences.chat-ping-notifications",
                                                        "Enable chat ping notifications"
                                                )),
                                                true,
                                                "Enabled",
                                                "Disabled"
                                        ),

                                        DialogInput.bool(
                                                "chat_sounds",
                                                Component.text(config.getString(
                                                        "onboarding.preferences.chat-sounds",
                                                        "Enable chat sounds"
                                                )),
                                                true,
                                                "Enabled",
                                                "Disabled"
                                        )
                                ))
                                .build()
                )
                .type(DialogType.notice(
                        ActionButton.builder(Component.text(
                                        config.getString(
                                                "onboarding.preferences.button",
                                                "Finish setup"
                                        )
                                ))
                                .action(DialogAction.customClick(
                                        ONBOARDING_PREFERENCES,
                                        null
                                ))
                                .build()
                ))
        );

        player.showDialog(dialog);
    }

    private void savePreferences(
            UUID uuid,
            DialogResponseView response
    ) {

        PlayerConfigurationSystem playerInfo = plugin.getPlayerInfo();

        if (playerInfo == null) {
            return;
        }

        Boolean chatPings = response.getBoolean("chat_pings");
        Boolean pingNotifications =
                response.getBoolean("chat_ping_notifications");
        Boolean chatSounds = response.getBoolean("chat_sounds");

        playerInfo.setSetting(
                uuid,
                PlayerConfigurationSystem.CHAT_PINGS,
                chatPings == null || chatPings
        );

        playerInfo.setSetting(
                uuid,
                PlayerConfigurationSystem.CHAT_PING_NOTIFICATIONS,
                pingNotifications == null || pingNotifications
        );

        playerInfo.setSetting(
                uuid,
                PlayerConfigurationSystem.CHAT_SOUNDS,
                chatSounds == null || chatSounds
        );
    }

    // --------------------------------------------------
    // ONBOARDING COMPLETION
    // --------------------------------------------------

    private void completeOnboarding(Player player) {

        UUID uuid = player.getUniqueId();

        if (onboardingCompleted.contains(uuid)) {
            return;
        }

        try {
            Files.writeString(
                    onboardingFile,
                    uuid + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND
            );

            onboardingCompleted.add(uuid);

            player.sendMessage(Component.text(
                    "Your account setup is complete!"
            ));

        } catch (IOException exception) {
            plugin.reportException(
                    "Player Setup onboarding completion",
                    exception
            );

            showPreferences(
                    player,
                    "Could not save your setup. Please try again."
            );
        }
    }

    // --------------------------------------------------
    // ONBOARDING EVENTS
    // --------------------------------------------------

    @EventHandler
    public void onOnboardingClick(PlayerCustomClickEvent event) {

        Key identifier = event.getIdentifier();

        if (!identifier.equals(ONBOARDING_WELCOME)
                && !identifier.equals(ONBOARDING_NICKNAME)
                && !identifier.equals(ONBOARDING_SECURITY)
                && !identifier.equals(ONBOARDING_PREFERENCES)) {
            return;
        }

        if (!(event.getCommonConnection()
                instanceof PlayerGameConnection connection)) {
            return;
        }

        Player player = connection.getPlayer();

        if (player == null || !player.isOnline()) {
            return;
        }

        UUID uuid = player.getUniqueId();

        DialogResponseView response = event.getDialogResponseView();

        if (response == null) {
            return;
        }

        // Welcome
        if (identifier.equals(ONBOARDING_WELCOME)) {

            if (plugin.getNicknames() != null &&
                    plugin.getNicknames().hasNickname(uuid)) {
                showSecurityQuestions(player, null);
            } else {
                showNickname(player, null);
            }

            return;
        }

        // Nickname
        if (identifier.equals(ONBOARDING_NICKNAME)) {

            if (plugin.getNicknames() == null) {
                showNickname(
                        player,
                        "The nickname system is currently unavailable."
                );
                return;
            }

            String nickname = response.getText("nickname");

            if (nickname == null ||
                    !plugin.getNicknames().isValidNickname(nickname)) {

                showNickname(
                        player,
                        "That nickname is invalid. Please try another."
                );

                return;
            }

            boolean saved = plugin.getNicknames().hasNickname(uuid)
                    || plugin.getNicknames().setNickname(uuid, nickname);

            if (!saved) {
                showNickname(
                        player,
                        "Could not save that nickname."
                );
                return;
            }

            showSecurityQuestions(player, null);
            return;
        }

        // Security questions
        if (identifier.equals(ONBOARDING_SECURITY)) {

            if (hasSecurityAnswers(uuid)) {
                showPreferences(player, null);
                return;
            }

            String[] answers = {
                    response.getText("answer1"),
                    response.getText("answer2"),
                    response.getText("answer3")
            };

            for (String answer : answers) {
                if (answer == null || answer.trim().isEmpty()) {
                    showSecurityQuestions(
                            player,
                            "Please answer all three questions."
                    );
                    return;
                }
            }

            if (!saveSecurityAnswers(uuid, answers)) {
                showSecurityQuestions(
                        player,
                        "Could not save your answers. Please try again."
                );
                return;
            }

            showPreferences(player, null);
            return;
        }

        // Preferences
        if (identifier.equals(ONBOARDING_PREFERENCES)) {

            try {
                savePreferences(uuid, response);
                completeOnboarding(player);

            } catch (Exception exception) {
                plugin.reportException(
                        "Player Setup preference saving",
                        exception
                );

                showPreferences(
                        player,
                        "Could not save your preferences. Please try again."
                );
            }
        }
    }

}