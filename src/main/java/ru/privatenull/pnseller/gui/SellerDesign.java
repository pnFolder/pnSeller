package ru.privatenull.pnseller.gui;

import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.support.item.HeadUtil;

/** Built-in textured GUI icons; they stay in code so server configs only contain gameplay and texts. */
public final class SellerDesign {

    public static final String BACK = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjllYTFkODYyNDdmNGFmMzUxZWQxODY2YmNhNmEzMDQwYTA2YzY4MTc3Yzc4ZTQyMzE2YTEwOThlNjBmYjdkMyJ9fX0=";
    public static final String NEXT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODI3MWE0NzEwNDQ5NWUzNTdjM2U4ZTgwZjUxMWE5ZjEwMmIwNzAwY2E5Yjg4ZTg4Yjc5NWQzM2ZmMjAxMDVlYiJ9fX0=";
    public static final String INFO = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTY0MzlkMmUzMDZiMjI1NTE2YWE5YTZkMDA3YTdlNzVlZGQyZDUwMTVkMTEzYjQyZjQ0YmU2MmE1MTdlNTc0ZiJ9fX0=";
    public static final String TOGGLE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNWY5ZTAyNzY4OTM1NTkzMzIxNDM3ZjJkNjcwOWE1OWE2ZTU0MzdlYjQzMDE2MzE5NjVlOWRmNTM1OWFjODdlZiJ9fX0=";
    public static final String DISABLED = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjc1NDgzNjJhMjRjMGZhODQ1M2U0ZDkzZTY4YzU5NjlkZGJkZTU3YmY2NjY2YzAzMTljMWVkMWU4NGQ4OTA2NSJ9fX0=";
    public static final String REWARD_COINS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjBhN2I5NGM0ZTU4MWI2OTkxNTlkNDg4NDZlYzA5MTM5MjUwNjIzN2M4OWE5N2M5MzI0OGEwZDhhYmM5MTZkNSJ9fX0=";
    public static final String REWARD_POINTS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjljODk5YzE0MzhjNGY4MTkyYTVjN2U2Yjc1OGZhYmE4ZmRkNTQ2MDRlZDg5YmY2MjI3YjZmY2MyYzc1YTQyMyJ9fX0=";
    public static final String PURCHASE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODdkODg1YjMyYjBkZDJkNmI3ZjFiNTgyYTM0MTg2ZjhhNTM3M2M0NjU4OWEyNzM0MjMxMzJiNDQ4YjgwMzQ2MiJ9fX0=";
    public static final String MENU = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNTk0OWExOGNiNTJjMjkzZmU3ZGU3YmExMDE0NjcxMzQwZWQ3ZmY4ZTVkNzA1YjJkNjBiZjg0ZDUzMTQ4ZTA0In19fQ==";
    public static final String CONTENT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzY3ZDVkMzdjZDY0Y2UzZmI1NzM3N2QyNWQ2MTUyYWE0YWMyZTM3OTU0MjQ4ZDVkOTFmODhmYmQ3OTFmNDc2NiJ9fX0=";
    public static final String NO_KEYS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMzc1YjM2YzM5NDVmZGFhMGM3NDA4MTg1MzFhOGY0NWJhY2QyNjk2Y2UyYWI4NWE5ZWE0NTI5MGFjY2YxODBjYyJ9fX0=";
    public static final String TITLE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTdhNTMwZjVjNTc0MmJmMTllMTc1YTRkNzhhZDQzNWFjMGY0Mzk2ZDNiNTQ2NGJkNjE4MmFiMzgyYWNhNDE3ZCJ9fX0=";
    public static final String LAYOUT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzk5MjRiY2ZkN2VjNmVhNDM3NDM4Yjc1YjcyZWU0MWEyYjU3MTA0ZGJhMjVlY2FmYTYxMThlNjhlMWI4MWM5ZCJ9fX0=";

    public static final String REWARD_COMMAND = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNmQwZjQwNjFiZmI3NjdhN2Y5MjJhNmNhNzE3NmY3YTliMjA3MDliZDA1MTI2OTZiZWIxNWVhNmZhOThjYTU1YyJ9fX0=";


    // Verified textures from minecraft-heads.com (each URL answers 200 on textures.minecraft.net).
    public static final String GUIDE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjY4ZTNlM2YzOTE1NGE4OTc2Nzg2YjJlYjZmNzkxMDhiOTMzZmRiOWJlMDMzYmE2YWViY2FhYWZmZjE4ZTNlMyJ9fX0=";
    public static final String BRUSH = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTQ1NmUyYzAwZjYxY2U3M2QzN2I2YjNlYjAwMzM3NGM4Njg1Zjc1M2NkMmMwMTAzZWZhZGY5NWYxNDNmZDk5MCJ9fX0=";
    public static final String FRAME = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODEyMmE1MDNkN2E2ZjU3ODAyYjAzYWY3NjI0MTk0YTRjNGY1MDc3YTk5YWUyMWRkMjc2Y2U3ZGI4OGJjMzhhZSJ9fX0=";
    public static final String CHEST = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMWY1NzViYjU0YTJlOTEzM2FhYTEzMTBhMTQ2NDJmNzhhMDE0ZmNjOTM2MDc3NDE3MTY2M2QzNGRiMjM2Y2NjNCJ9fX0=";
    public static final String MONEY_BAG = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmY3NWQxYjc4NWQxOGQ0N2IzZWE4ZjBhN2UwZmQ0YTFmYWU5ZTdkMzIzY2YzYjEzOGM4Yzc4Y2ZlMjRlZTU5In19fQ==";
    public static final String GOLD_INGOTS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTExNWYyMTk0ZmZlMjJlMTJiMjA0N2QwOTI4OGQ4ZWM3Mjk0ZDRmOGM3ODRiNGNjNzViMThmZjQ1MjUxNjk1MSJ9fX0=";
    public static final String LOCK = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODE5OWI1ZWUzMjBlNzk5N2Q5MWJiNWY4NjY1ZjNkMzJhZTQ5MjBlMDNjNmIzZDliN2VlY2E2OTcxMTk5OTcifX19";
    public static final String KEY = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTdhOTc3MmY3ODMxMmIxNDE1NmE0ZThiNjZhNTQ4YjE3MjViYTY5MWI4YjdhMDY2OGFmNjE2MWMyYjgzOGU5YiJ9fX0=";
    public static final String NAME_TAG = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMmFkOGEzYTNiMzZhZGQ1ZDk1NDFhOGVjOTcwOTk2ZmJkY2RlYTk0MTRjZDc1NGM1MGU0OGU1ZDM0ZjFiZjYwYSJ9fX0=";
    public static final String CLOCK = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvY2JiYzA2YThkNmIxNDkyZTQwZjBlN2MzYjYzMmI2ZmQ4ZTY2ZGM0NWMxNTIzNDk5MGNhYTU0MTBhYzNhYzNmZCJ9fX0=";
    public static final String TROPHY = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZjk3ZTJjOGI4Mjc2Mjc2ZTM4ZGVjYTg4NTA4NzJkNTllY2M5YzFmMzhmMmFkY2U0MDg1OGVkYjllNjM0ZDdiYSJ9fX0=";
    public static final String PERCENT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOThjMmJkZjY0ZDgxOTZjNTQ2Y2EyYzU2MjgyNjliMzk1NTc5MzU3MGJmZTdhNTRkOThmYWE0ZjA5ZmIyNGQifX19";
    public static final String SHOP = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWY2MmZiNTAwODhiNjVlOThmY2M5MWExODE2MjNlZjlhMGQ4MmM4OGZjMGUwZjdmNTdmZWVkZWEzNDg3MWFiNSJ9fX0=";
    public static final String EYE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTJiNDc1OGJkZWNjMzljZTM1MGE1ZWFlZjVjMzM5MTk3M2ZjZDViYjRhMTJjYTY2MDUxNWNiNmNlOTBkZjU1MSJ9fX0=";
    public static final String PLUS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNWZmMzE0MzFkNjQ1ODdmZjZlZjk4YzA2NzU4MTA2ODFmOGMxM2JmOTZmNTFkOWNiMDdlZDc4NTJiMmZmZDEifX19";
    public static final String CROSS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmViNTg4YjIxYTZmOThhZDFmZjRlMDg1YzU1MmRjYjA1MGVmYzljYWI0MjdmNDYwNDhmMThmYzgwMzQ3NWY3In19fQ==";
    public static final String ARROW_LEFT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODU1MGI3Zjc0ZTllZDc2MzNhYTI3NGVhMzBjYzNkMmU4N2FiYjM2ZDRkMWY0Y2E2MDhjZDQ0NTkwY2NlMGIifX19";
    public static final String ARROW_RIGHT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTYzMzlmZjJlNTM0MmJhMThiZGM0OGE5OWNjYTY1ZDEyM2NlNzgxZDg3ODI3MmY5ZDk2NGVhZDNiOGFkMzcwIn19fQ==";
    public static final String GEAR = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZGI0ODk4YzE0NDI4ZGQyZTQwMTFkOWJlMzc2MGVjNmJhYjUyMWFlNTY1MWY2ZTIwYWQ1MzQxYTBmNWFmY2UyOCJ9fX0=";
    public static final String SPEAKER = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOWFhNmFiNGE4YWYxNzg5NTFlNWEyYWMxOTU1YmI2NWE5NTQ0YzZiYmQzYWMyYTc0YTkxZDE4MmZiZGE3OTcwOCJ9fX0=";
    public static final String DIAMOND = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTQ4OTY5YzU2MmI3MTFlZGQxOTJmMTU3NjIxOTk5MDk1ZDM3MmNjNzhkOTEwZTY5MjA3ZjY2ODQ5OWNjNmRmYyJ9fX0=";
    public static final String VAULT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjc1MDVjYjQ1YTBkZmM0ZWMwYjc0MWFkYmNlNmI1MDU2ZWQ1MWFiYTYzZmVhOWIyZDY2ZDc1OGNhYzBmMjQxMiJ9fX0=";
    public static final String HOURGLASS = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMWI5YWRkNDNlMGU3NzBiN2M0Y2NkY2Y2NzA4ZjhiOWU4NzVmZjEzYjJhNzVhYjYzZmY2OWYyZjBlNTdhZjllNSJ9fX0=";

    private SellerDesign() {
    }

    /** The plain item that stands in for a textured head when heads are switched off. */
    public static org.bukkit.Material materialFor(String texture) {
        if (texture == null) return org.bukkit.Material.PAPER;
        if (texture.equals(BACK) || texture.equals(NEXT)) return org.bukkit.Material.ARROW;
        if (texture.equals(INFO)) return org.bukkit.Material.BOOK;
        if (texture.equals(TOGGLE)) return org.bukkit.Material.LEVER;
        if (texture.equals(DISABLED)) return org.bukkit.Material.BARRIER;
        if (texture.equals(REWARD_COINS)) return org.bukkit.Material.GOLD_INGOT;
        if (texture.equals(REWARD_POINTS)) return org.bukkit.Material.PRISMARINE_CRYSTALS;
        if (texture.equals(PURCHASE)) return org.bukkit.Material.EMERALD;
        if (texture.equals(MENU)) return org.bukkit.Material.ENDER_EYE;
        if (texture.equals(CONTENT)) return org.bukkit.Material.CHEST;
        if (texture.equals(NO_KEYS)) return org.bukkit.Material.TRIPWIRE_HOOK;
        if (texture.equals(TITLE)) return org.bukkit.Material.NAME_TAG;
        if (texture.equals(LAYOUT)) return org.bukkit.Material.PAINTING;
        if (texture.equals(REWARD_COMMAND)) return org.bukkit.Material.COMMAND_BLOCK;
        if (texture.equals(GUIDE)) return org.bukkit.Material.BOOK;
        if (texture.equals(BRUSH)) return org.bukkit.Material.PAINTING;
        if (texture.equals(FRAME)) return org.bukkit.Material.ITEM_FRAME;
        if (texture.equals(CHEST)) return org.bukkit.Material.CHEST;
        if (texture.equals(MONEY_BAG)) return org.bukkit.Material.GOLD_BLOCK;
        if (texture.equals(GOLD_INGOTS)) return org.bukkit.Material.GOLD_INGOT;
        if (texture.equals(LOCK)) return org.bukkit.Material.IRON_DOOR;
        if (texture.equals(KEY)) return org.bukkit.Material.TRIPWIRE_HOOK;
        if (texture.equals(NAME_TAG)) return org.bukkit.Material.NAME_TAG;
        if (texture.equals(CLOCK)) return org.bukkit.Material.CLOCK;
        if (texture.equals(TROPHY)) return org.bukkit.Material.EXPERIENCE_BOTTLE;
        if (texture.equals(PERCENT)) return org.bukkit.Material.COMPASS;
        if (texture.equals(SHOP)) return org.bukkit.Material.EMERALD;
        if (texture.equals(EYE)) return org.bukkit.Material.ENDER_EYE;
        if (texture.equals(PLUS)) return org.bukkit.Material.LIME_CONCRETE;
        if (texture.equals(CROSS)) return org.bukkit.Material.RED_CONCRETE;
        if (texture.equals(ARROW_LEFT) || texture.equals(ARROW_RIGHT)) return org.bukkit.Material.ARROW;
        if (texture.equals(GEAR)) return org.bukkit.Material.COMPARATOR;
        if (texture.equals(SPEAKER)) return org.bukkit.Material.NOTE_BLOCK;
        if (texture.equals(DIAMOND)) return org.bukkit.Material.DIAMOND;
        if (texture.equals(VAULT)) return org.bukkit.Material.ENDER_CHEST;
        if (texture.equals(HOURGLASS)) return org.bukkit.Material.REPEATER;
        return org.bukkit.Material.PAPER;
    }

    public static ItemStack head(String texture, String name) {
        return HeadUtil.create(texture, name);
    }
}
