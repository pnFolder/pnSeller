package ru.privatenull.pnseller.integration;

import org.bukkit.plugin.java.JavaPlugin;
import org.pnfolder.pnlibrary.common.minecraft.MinecraftVersion;
import org.pnfolder.pnlibrary.localization.TranslationRequest;
import org.pnfolder.pnlibrary.api.placeholders.PlaceholderService;
import org.pnfolder.pnlibrary.api.diagnostics.DiagnosticConfiguration;
import org.pnfolder.pnlibrary.api.diagnostics.report.DiagnosticContainer;
import org.pnfolder.pnlibrary.api.logging.MessageBox;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.plugin.PluginRegistration;
import org.pnfolder.pnlibrary.api.remote.PolicyErrorAction;
import org.pnfolder.pnlibrary.api.remote.RemotePolicySettings;
import org.pnfolder.pnlibrary.api.runtime.PnLibrary;
import org.pnfolder.pnlibrary.api.runtime.PnLibraryIdentity;
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider;
import org.pnfolder.pnlibrary.api.updates.product.UpdateChannel;
import org.pnfolder.pnlibrary.api.updates.UpdateRegistration;
import org.pnfolder.pnlibrary.api.updates.state.UpdateSnapshot;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnseller.support.task.PluginTasks;
import ru.privatenull.pnseller.support.task.TaskBackend;

import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;

/** Managed pnLibrary integration loaded only after the dependency is enabled. */
public final class PnLibraryRuntime implements PnRuntime {

    public static final String MINIMUM_VERSION = "0.1.0-dev.6";
    private static final String MODULE_ID = "pnseller";
    private static final int BSTATS_PROJECT_ID = 35033;
    private static final String FASTSTATS_TOKEN = "75f20bf1bbcc259681dea8e170c24e87";
    private static final String POLICY_SOURCE =
            "https://raw.githubusercontent.com/pnFolder/pnlibrary-policy/main/.pnlibrary/policies/PnSellerPolicy.java";
    private static final String PLACEHOLDER_NAMESPACE = "pnseller";
    private static final String UPDATE_OWNER = "PnFolder";
    private static final String UPDATE_REPOSITORY = "pnSeller";

    private final JavaPlugin owner;
    private final PnLibrary runtime;
    private PluginRegistration registration;
    private ModuleContext module;
    private RuntimeData data;

    private PnLibraryRuntime(JavaPlugin owner, PnLibrary runtime) {
        this.owner = owner;
        this.runtime = runtime;
    }

    public static PnRuntime connect(JavaPlugin owner) {
        PnLibrary runtime = PnLibraryProvider.get();
        if (!runtime.isAtLeastVersion(MINIMUM_VERSION)) {
            throw new IllegalStateException("pnSeller требует pnLibrary " + MINIMUM_VERSION
                    + " или новее, установлена " + runtime.getVersion());
        }
        return new PnLibraryRuntime(owner, runtime);
    }

    @Override
    public void register(RuntimeData runtimeData) {
        if (registration != null) throw new IllegalStateException("pnSeller уже зарегистрирован в pnLibrary");
        registration = runtime.getPlugins().register(owner);
        Log.plugin(owner);
        try {
            module = registration.registerModule(MODULE_ID, builder -> builder
                    .diagnostics(owner.getDataFolder().toPath(), DiagnosticContainer.builder("pnseller")
                            .snapshot(runtimeData::diagnostics)
                            .configuration(DiagnosticConfiguration.builder("config.yml")
                                    .secretKeyRegex("(?i).*(password|passwd|secret|token|uri|url|user(name)?)$")
                                    .build())
                            .build())
                    // A policy that cannot be checked (offline server, JRE without a compiler) never stops pnSeller;
                    // only an explicit denial from the policy does.
                    .remotePolicy(RemotePolicySettings.builder()
                            .source(POLICY_SOURCE)
                            .onError(PolicyErrorAction.KEEP_RUNNING)
                            .support(PnLibraryIdentity.SUPPORT_URL)
                            .build())
                    .metrics(metrics -> metrics.bStats(BSTATS_PROJECT_ID).fastStats(FASTSTATS_TOKEN))
                    .updates(UPDATE_OWNER, UPDATE_REPOSITORY, updater -> updater
                            .channel(UpdateChannel.STABLE)
                            .automaticDownload(false)
                            .configurationBackup(owner.getDataFolder().toPath(), backupFiles())
                            .artifact("(?i)^pnSeller-[0-9].*\\.jar$", 17)));
        } catch (RuntimeException failure) {
            closeRegistration();
            throw failure;
        }
        Log.attach(owner, module);
        this.data = runtimeData;
    }

    @Override
    public void started(int categories, int products) {
        if (module == null) return;
        boolean published = registerPlaceholders(data);
        MessageBox box = module.getLifecycle().enabled()
                .ok("Категории", String.valueOf(categories))
                .ok("Товары", String.valueOf(products));
        if (published) box.ok("Плейсхолдеры", "%pnseller_*%");
        else box.warn("Плейсхолдеры", "не зарегистрированы");
        optional(box, "Vault", "экономика");
        optional(box, "PlayerPoints", "валюта очков");
        optional(box, "ProtocolLib", "быстрое обновление меню");
        optional(box, "LuckPerms", "права и лимиты");
        box.ok("Диагностика", "/pn debug " + MODULE_ID).show();
    }

    @Override
    public void stopped() {
        if (module == null || module.isClosed()) return;
        try {
            module.getLifecycle().disabled()
                    .ok("Данные", "статистика, рынок и задания сохранены")
                    .show();
        } catch (RuntimeException failure) {
            owner.getLogger().log(Level.FINE, "Не удалось вывести сообщение об остановке pnSeller", failure);
        }
    }

    private void optional(MessageBox box, String plugin, String purpose) {
        if (owner.getServer().getPluginManager().isPluginEnabled(plugin)) box.ok(plugin, purpose);
        else box.skip(plugin, "не установлен, " + purpose + " недоступна");
    }

    /**
     * Publishes %pnseller_sold%, %pnseller_earned_<currency>%, %pnseller_categories%, %pnseller_products% and
     * %pnseller_version% through PlaceholderAPI. A failure here must never stop the plugin.
     */
    private boolean registerPlaceholders(RuntimeData data) {
        try {
            PlaceholderService service = module.getPlaceholders();
            service.register("sold", String.class, builder -> builder
                    .resolve(request -> String.valueOf(data.soldItems(request.getPlayerId())))
                    .fallback("0")
                    .publishToPlaceholderApi(PLACEHOLDER_NAMESPACE, "sold"));
            service.register("earned", String.class, builder -> builder
                    .resolve(request -> data.earned(request.getPlayerId(), request.getParameters().get("value")))
                    .fallback("0")
                    .publishToPlaceholderApi(PLACEHOLDER_NAMESPACE, "earned"));
            service.register("categories", String.class, builder -> builder
                    .resolve(request -> String.valueOf(data.categoryCount()))
                    .fallback("0")
                    .publishToPlaceholderApi(PLACEHOLDER_NAMESPACE, "categories"));
            service.register("products", String.class, builder -> builder
                    .resolve(request -> String.valueOf(data.productCount()))
                    .fallback("0")
                    .publishToPlaceholderApi(PLACEHOLDER_NAMESPACE, "products"));
            service.register("version", String.class, builder -> builder
                    .resolve(request -> data.version())
                    .publishToPlaceholderApi(PLACEHOLDER_NAMESPACE, "version"));
            return true;
        } catch (RuntimeException | LinkageError failure) {
            Log.error("Плейсхолдеры pnSeller не зарегистрированы; остальные функции работают.", failure);
            return false;
        }
    }

    @Override
    public void registerCommand(String name, java.util.List<String> aliases,
                                java.util.function.Consumer<org.bukkit.command.CommandSender> handler) {
        module.registerCommand(org.pnfolder.pnlibrary.api.commands.definition.CommandDefinition.builder(name)
                .aliases(aliases.toArray(String[]::new))
                .executes(context -> {
                    org.bukkit.command.CommandSender sender = org.bukkit.Bukkit.getConsoleSender();
                    if (!context.getSender().isConsole()) {
                        try {
                            org.bukkit.entity.Player player =
                                    org.bukkit.Bukkit.getPlayer(java.util.UUID.fromString(context.getSender().getId()));
                            if (player != null) sender = player;
                        } catch (IllegalArgumentException notPlayer) {
                            // Not a player (for example a command block): handled like the console.
                        }
                    }
                    handler.accept(sender);
                })
                .build());
    }

    @Override
    public String updateStatus(String currentVersion) {
        UpdateRegistration updates = module == null ? null : module.getUpdates();
        if (updates == null) return "&7проверяется";
        UpdateSnapshot snapshot = updates.getSnapshot();
        return switch (snapshot.getState()) {
            case CHECKING, DOWNLOADING -> "&7проверяется";
            case UPDATE_AVAILABLE, UPDATE_STAGED -> {
                String latest = snapshot.getLatestVersion();
                yield "&eдоступно &f" + currentVersion + " &8→ &#D8DF9D"
                        + (latest == null || latest.isBlank() ? "неизвестно" : latest);
            }
            case FAILED -> "&cпроверка недоступна";
            case INCOMPATIBLE, BLOCKED -> "&eновая версия несовместима с сервером";
            case FROZEN -> "&7обновления приостановлены";
            case ROLLED_BACK -> "&7выполнен откат версии";
            case UP_TO_DATE -> "&aактуальная версия";
        };
    }

    @Override
    public TaskBackend taskBackend() {
        return (action, delayTicks, periodTicks, async) -> {
            TaskSpec.Builder spec = TaskSpec.builder()
                    .delayTicks(delayTicks)
                    .execution(async ? TaskExecution.async() : TaskExecution.global())
                    .action(context -> action.run());
            if (periodTicks > 0L) spec.intervalTicks(periodTicks);
            org.pnfolder.pnlibrary.api.tasks.TaskHandle handle = module.getTasks().schedule(spec.build());
            return PluginTasks.handle(owner, !async, handle::cancel, handle::isCancelled);
        };
    }

    @Override
    public void loadTranslations(String serverVersion, String locale, Consumer<Map<String, String>> target) {
        if (module == null) return;
        try {
            MinecraftVersion version = MinecraftVersion.parse(serverVersion);
            if (!version.getKnown()) {
                Log.info("pnLibrary не знает версию сервера " + serverVersion
                        + ", названия предметов берутся из встроенного файла.");
                return;
            }
            TranslationRequest request = TranslationRequest.builder().version(version).locale(locale).build();
            module.getLocalization().load(request).whenComplete((bundle, failure) -> {
                if (failure != null || bundle == null) {
                    Log.info("Переводы Minecraft недоступны (нет сети?), "
                            + "названия предметов берутся из встроенного файла.");
                    return;
                }
                target.accept(bundle.locale(locale).translations());
            });
        } catch (RuntimeException | LinkageError failure) {
            owner.getLogger().log(Level.FINE, "Не удалось запросить переводы у pnLibrary", failure);
        }
    }

    /** Files the updater copies aside before it replaces the jar. */
    private String[] backupFiles() {
        java.util.List<String> files = new java.util.ArrayList<>(
                java.util.List.of("config.yml", "messages.yml", "gui.yml", "stats.yml"));
        java.io.File[] categories = new java.io.File(owner.getDataFolder(), "categories").listFiles();
        if (categories != null) {
            for (java.io.File category : categories) files.add("categories/" + category.getName());
        }
        return files.toArray(String[]::new);
    }

    @Override
    public boolean acquireCooldown(java.util.UUID playerId, String key, long millis) {
        if (module == null || playerId == null || millis <= 0L) return true;
        try {
            return module.getCooldowns().acquire(playerId, key, java.time.Duration.ofMillis(millis)).getAllowed();
        } catch (RuntimeException | LinkageError failure) {
            return true;
        }
    }

    @Override
    public void reportError(Throwable failure, String context) {
        if (module == null || failure == null) return;
        try {
            module.getErrors().capture(failure, context, false, Map.of());
        } catch (RuntimeException | LinkageError ignored) {
            // Error reporting is best effort and must never cause another failure.
        }
    }

    @Override
    public void checkUpdates() {
        UpdateRegistration updates = module == null ? null : module.getUpdates();
        if (updates != null) updates.checkNow();
    }

    @Override
    public void downloadUpdate() {
        UpdateRegistration updates = module == null ? null : module.getUpdates();
        if (updates != null) updates.downloadNow();
    }

    @Override
    public String supportUrl() {
        return PnLibraryIdentity.SUPPORT_URL;
    }

    @Override
    public void close() {
        Log.detach();
        module = null;
        closeRegistration();
    }

    private void closeRegistration() {
        PluginRegistration closing = registration;
        registration = null;
        if (closing != null && !closing.isClosed()) closing.close();
    }
}
