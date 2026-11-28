package com.example.buckshot.game;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

import java.util.List;
import java.util.Random;

public enum RouletteItem {
    SHOTGUN(
            "shotgun",
            "Shotgun",
            NamedTextColor.RED,
            Material.CROSSBOW,
            List.of(
                    "Klik kanan: Buka GUI pilih target",
                    "Klik kanan pemain: Tembak langsung"
            ),
            false
    ),
    MAGNIFYING_GLASS(
            "magnifying_glass",
            "Kaca Pembesar",
            NamedTextColor.YELLOW,
            Material.SPYGLASS,
            List.of("Klik kanan untuk mengintip peluru paling depan."),
            true
    ),
    HANDSAW(
            "handsaw",
            "Gergaji",
            NamedTextColor.GOLD,
            Material.IRON_AXE,
            List.of("Klik kanan untuk menggandakan damage tembakan berikutnya (x2)."),
            true
    ),
    HANDCUFFS(
            "handcuffs",
            "Borgol",
            NamedTextColor.LIGHT_PURPLE,
            Material.IRON_CHAIN,
            List.of("Klik kanan pemain lain agar giliran berikutnya dilewati."),
            true
    ),
    CIGARETTE(
            "cigarette",
            "Rokok",
            NamedTextColor.GREEN,
            Material.BLAZE_ROD,
            List.of("Klik kanan untuk memulihkan +1 HP."),
            true
    ),
    BEER(
            "beer",
            "Bir",
            NamedTextColor.AQUA,
            Material.HONEY_BOTTLE,
            List.of("Klik kanan untuk membuang peluru paling depan dari chamber."),
            true
    ),
    INVERTER(
            "inverter",
            "Inverter",
            NamedTextColor.DARK_PURPLE,
            Material.COMPARATOR,
            List.of("Klik kanan untuk membalik jenis peluru paling depan (LIVE <-> BLANK)."),
            true
    ),
    ADRENALINE(
            "adrenaline",
            "Adrenalin",
            NamedTextColor.DARK_AQUA,
            Material.SUGAR,
            List.of("Klik kanan pemain lain untuk mencuri 1 item acak miliknya."),
            true
    );

    private static final List<RouletteItem> TACTICAL_ITEMS = List.of(
            MAGNIFYING_GLASS, HANDSAW, HANDCUFFS, CIGARETTE, BEER, INVERTER, ADRENALINE
    );

    private final String id;
    private final String displayName;
    private final NamedTextColor color;
    private final Material material;
    private final List<String> loreLines;
    private final boolean tactical;

    RouletteItem(String id, String displayName, NamedTextColor color, Material material, List<String> loreLines, boolean tactical) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
        this.material = material;
        this.loreLines = loreLines;
        this.tactical = tactical;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public NamedTextColor getColor() {
        return color;
    }

    public Material getMaterial() {
        return material;
    }

    public List<String> getLoreLines() {
        return loreLines;
    }

    public boolean isTactical() {
        return tactical;
    }

    public static RouletteItem randomTactical(Random random) {
        return TACTICAL_ITEMS.get(random.nextInt(TACTICAL_ITEMS.size()));
    }

    public static RouletteItem fromId(String id) {
        if (id == null) return null;
        for (RouletteItem item : values()) {
            if (item.id.equals(id)) {
                return item;
            }
        }
        return null;
    }
}
