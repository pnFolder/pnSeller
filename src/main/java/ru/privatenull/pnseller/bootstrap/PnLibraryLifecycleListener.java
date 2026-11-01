package ru.privatenull.pnseller.bootstrap;

import ru.privatenull.pnseller.integration.Log;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import ru.privatenull.pnseller.PnSellerPlugin;

/** Keeps pnSeller from outliving the shared runtime during shutdown or manual unload. */
public final class PnLibraryLifecycleListener implements Listener {

    private final PnSellerPlugin plugin;

    public PnLibraryLifecycleListener(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPluginDisable(PluginDisableEvent event) {
        if (!event.getPlugin().getName().equalsIgnoreCase("pnLibrary") || !plugin.isEnabled()) return;
        Log.warning("pnLibrary отключается; pnSeller будет безопасно остановлен первым.");
        plugin.getServer().getPluginManager().disablePlugin(plugin);
    }
}
