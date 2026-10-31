package ru.privatenull.pnseller.gui.editor;

import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.seller.Template;

/**
 * The studio has no list of sellers: the admin always works on the one buyer of the server. This class only makes
 * sure that buyer exists and sends the admin to its workbench.
 */
final class StudioHome {

    /** Slots of a card grid: seven columns by four rows. */
    static final int[] GRID = grid();

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;

    StudioHome(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
    }

    private static int[] grid() {
        int[] slots = new int[28];
        int index = 0;
        for (int row = 1; row <= 4; row++) for (int column = 1; column <= 7; column++) slots[index++] = row * 9 + column;
        return slots;
    }

    void open(Player player, int ignoredPage) {
        Seller main = plugin.getSellers().main();
        if (main == null) main = plugin.getSellers().get("main");
        if (main == null && !plugin.getSellers().all().isEmpty()) main = plugin.getSellers().all().get(0);
        if (main == null) {
            Template classic = plugin.getTemplates().get("classic");
            if (classic == null || !plugin.getSellers().createFrom("main", classic)) {
                kit.fail(player, "&cНе удалось создать скупщика, подробности в консоли.");
                return;
            }
            main = plugin.getSellers().get("main");
            kit.say(player, "&aСоздан скупщик по умолчанию. Дальше идите по шагам 1-4.");
        }
        if (main != null) studio.workbench().open(player, main.id());
    }
}
