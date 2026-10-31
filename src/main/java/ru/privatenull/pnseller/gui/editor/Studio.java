package ru.privatenull.pnseller.gui.editor;

import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.seller.SellerType;

/**
 * The in-game studio behind {@code /seller} for admins: a home page with every seller, a gallery of schematics,
 * a workbench per seller, a canvas to paint its menu, a showcase to pin products, and the catalog and plugin settings.
 */
public final class Studio {

    private final EditorKit kit;
    private final StudioHome home;
    private final TemplateGallery gallery;
    private final Workbench workbench;
    private final Canvas canvas;
    private final Showcase showcase;
    private final DecorEditor decor;
    private final EditorMenus catalog;
    private final SettingsEditor settings;
    private final QuestEditor quests;

    public Studio(PnSellerPlugin plugin) {
        this.kit = new EditorKit(plugin);
        this.home = new StudioHome(plugin, kit, this);
        this.gallery = new TemplateGallery(plugin, kit, this);
        this.workbench = new Workbench(plugin, kit, this);
        this.canvas = new Canvas(plugin, kit, this);
        this.showcase = new Showcase(plugin, kit, this);
        this.decor = new DecorEditor(plugin, kit, this);
        this.catalog = new EditorMenus(plugin, this);
        this.settings = new SettingsEditor(plugin, kit, who -> home.open(who, 0));
        this.quests = new QuestEditor(plugin, kit, this);
    }

    /** The studio's front page. */
    public void open(Player player) {
        home.open(player, 0);
    }

    StudioHome home() {
        return home;
    }

    TemplateGallery gallery() {
        return gallery;
    }

    Workbench workbench() {
        return workbench;
    }

    Canvas canvas() {
        return canvas;
    }

    Showcase showcase() {
        return showcase;
    }

    DecorEditor decor() {
        return decor;
    }

    EditorMenus catalog() {
        return catalog;
    }

    SettingsEditor settings() {
        return settings;
    }

    QuestEditor quests() {
        return quests;
    }

    static String typeName(SellerType type) {
        return switch (type) {
            case SHOP -> "магазин (клик по товару)";
            case DEPOSIT -> "положи и продай";
            case HUB -> "хаб (кнопки скупщиков)";
        };
    }

    /** One line that tells what the seller's menu is: kind and size. */
    static String schemeName(Seller seller) {
        String kind = seller.shelf() == Seller.Shelf.MARKET ? "биржа"
                : seller.manual() ? "витрина" : switch (seller.type()) {
            case SHOP -> "магазин";
            case DEPOSIT -> "положи и продай";
            case HUB -> "хаб";
        };
        return kind + ", " + seller.layout().rows() + " ряд.";
    }
}
