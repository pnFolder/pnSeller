package ru.privatenull.pnseller.integration;

import ru.privatenull.pnseller.support.task.TaskBackend;

import java.util.Map;
import java.util.function.Consumer;

/** pnSeller-facing boundary that keeps optional pnLibrary API types out of the plugin entry point. */
public interface PnRuntime extends AutoCloseable {

    /** Registers pnSeller with pnLibrary. Called first, so that {@link #taskBackend()} is ready for the whole start. */
    void register(RuntimeData data);

    /** Reports that pnSeller has started: shows the console card and publishes placeholders. */
    void started(int categories, int products);

    /** Shows the shutdown card. Called before the registration is closed. */
    void stopped();

    /** Scheduling through pnLibrary's task scope. */
    TaskBackend taskBackend();

    /**
     * Registers a command through pnLibrary (no plugin.yml entry). The handler receives the Bukkit sender:
     * the player, or the console for every other sender.
     */
    void registerCommand(String name, java.util.List<String> aliases,
                         java.util.function.Consumer<org.bukkit.command.CommandSender> handler);

    String updateStatus(String currentVersion);

    /**
     * Loads the Minecraft translation table for the server version asynchronously and hands it to {@code target}.
     * Nothing is delivered when the version is unknown to the library or the table cannot be loaded.
     */
    void loadTranslations(String serverVersion, String locale, Consumer<Map<String, String>> target);

    String supportUrl();

    /**
     * Takes a cooldown slot from pnLibrary's shared cooldown service.
     * Returns false while {@code key} is still cooling down for the player; true when it is free or unavailable.
     */
    boolean acquireCooldown(java.util.UUID playerId, String key, long millis);

    /** Hands a failure to pnLibrary's error reporter. Never throws. */
    void reportError(Throwable failure, String context);

    /** Asks the updater to look for a new release right now. */
    void checkUpdates();

    /** Asks the updater to download the available release into the update folder. */
    void downloadUpdate();

    @Override
    void close();
}
