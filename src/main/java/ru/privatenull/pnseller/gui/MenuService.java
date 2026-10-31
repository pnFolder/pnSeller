package ru.privatenull.pnseller.gui;

import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.editor.Studio;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.seller.SellerType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Entry point for every menu plus the chat prompts the editor uses for free-text input. */
public final class MenuService {

    private record Prompt(Consumer<String> onInput, Runnable onCancel, long expires) {
    }

    private final PnSellerPlugin plugin;
    private final ShopMenu shop;
    private final DepositMenu deposit;
    private final HubMenu hub;
    private final Studio studio;
    private final QuestsMenu quests;
    private final MenuKit kit;
    private static final long PROMPT_TIMEOUT_MILLIS = 60_000L;

    private final Map<UUID, Prompt> prompts = new ConcurrentHashMap<>();

    public MenuService(PnSellerPlugin plugin) {
        this.plugin = plugin;
        this.kit = new MenuKit(plugin);
        this.shop = new ShopMenu(plugin, kit);
        this.deposit = new DepositMenu(plugin, kit);
        this.hub = new HubMenu(plugin, kit);
        this.studio = new Studio(plugin);
        this.quests = new QuestsMenu(plugin);
    }

    public MenuKit kit() {
        return kit;
    }

    public ShopMenu shop() {
        return shop;
    }

    /** Opens the seller {@code id} (or the main one) for the player, honouring its permission and type. */
    public void openSeller(Player player, String id, String categoryId) {
        Seller seller = id == null || id.isBlank() ? plugin.getSellers().main() : plugin.getSellers().get(id);
        if (seller == null || !seller.enabled()) {
            player.sendMessage(plugin.getMessages().text("seller-not-found"));
            plugin.playSound(player, "error");
            return;
        }
        if (!seller.permission().isEmpty() && !player.hasPermission(seller.permission())) {
            player.sendMessage(plugin.getMessages().text("seller-no-permission"));
            plugin.playSound(player, "error");
            return;
        }
        open(player, seller, categoryId);
    }

    public void openShop(Player player, String categoryId) {
        openSeller(player, null, categoryId);
    }

    private void open(Player player, Seller seller, String categoryId) {
        switch (seller.type()) {
            case DEPOSIT -> deposit.open(player, seller);
            case HUB -> hub.open(player, seller);
            default -> shop.open(player, seller, categoryId);
        }
    }

    /** Opens the first hub seller, or the main seller when the server has no hub. */
    public void openHub(Player player) {
        for (Seller seller : plugin.getSellers().all()) {
            if (seller.type() == SellerType.HUB && seller.enabled()) {
                openSeller(player, seller.id(), null);
                return;
            }
        }
        openSeller(player, null, null);
    }

    public void openQuests(Player player, String backTo) {
        quests.open(player, backTo);
    }

    public void openQuestLine(Player player, String lineId) {
        quests.openLine(player, lineId);
    }

    public void openStudio(Player player) {
        studio.open(player);
    }

    /**
     * Closes the player's menu and waits for their next chat line. {@code cancel} (or "отмена") calls
     * {@code onCancel}; any other line is handed to {@code onInput} on the server thread.
     */
    public void ask(Player player, String question, Consumer<String> onInput, Runnable onCancel) {
        player.closeInventory();
        prompts.put(player.getUniqueId(), new Prompt(onInput, onCancel, System.currentTimeMillis() + PROMPT_TIMEOUT_MILLIS));
        player.sendMessage(plugin.getMessages().text("prompt", "question", question));
        player.sendMessage(plugin.getMessages().text("prompt-cancel"));
    }

    /** A prompt nobody answers expires, so chat never stays swallowed by an editor the admin walked away from. */
    public boolean hasPrompt(UUID playerId) {
        Prompt prompt = prompts.get(playerId);
        if (prompt == null) return false;
        if (prompt.expires() >= System.currentTimeMillis()) return true;
        prompts.remove(playerId, prompt);
        return false;
    }

    /** Consumes a chat line for a pending prompt. Returns false when the player has none. */
    public boolean answer(Player player, String line) {
        Prompt prompt = prompts.remove(player.getUniqueId());
        if (prompt == null) return false;
        String text = line.trim();
        boolean cancel = text.equalsIgnoreCase("cancel") || text.equalsIgnoreCase("отмена");
        plugin.tasks().run(() -> {
            if (!player.isOnline()) return;
            if (cancel) {
                player.sendMessage(plugin.getMessages().text("prompt-cancelled"));
                prompt.onCancel().run();
            } else {
                prompt.onInput().accept(text);
            }
        });
        return true;
    }

    public void forget(UUID playerId) {
        prompts.remove(playerId);
    }

    /** Closes every pnSeller menu; deposit menus hand their items back while closing. */
    public void closeAll() {
        prompts.clear();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            var top = player.getOpenInventory().getTopInventory();
            if (top.getHolder() instanceof SellerHolder) player.closeInventory();
        }
    }
}
