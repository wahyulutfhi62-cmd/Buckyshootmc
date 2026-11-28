package com.example.buckshot.item;

import com.example.buckshot.game.RouletteItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class ItemFactory {
    private final JavaPlugin plugin;
    private final NamespacedKey itemKey;

    public ItemFactory(JavaPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "buckshot_item");
    }

    public ItemStack create(RouletteItem type) {
        ItemStack stack = new ItemStack(type.getMaterial(), 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(type.getDisplayName(), type.getColor())
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));

            List<Component> lore = type.getLoreLines().stream()
                    .<Component>map(line -> Component.text(line, NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false))
                    .toList();
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, type.getId());

            applyCustomModelData(meta, type);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void applyCustomModelData(ItemMeta meta, RouletteItem type) {
        if (!plugin.getConfig().getBoolean("resource-pack.enabled", true)) {
            return;
        }

        CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        int numericId = plugin.getConfig().getInt("resource-pack.custom-model-data." + type.getId(), 0);
        if (numericId > 0) {
            cmd.setFloats(List.of((float) numericId));
        }
        cmd.setStrings(List.of(type.getId()));
        meta.setCustomModelDataComponent(cmd);
    }

    public RouletteItem identify(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return null;
        }
        String id = stack.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        return RouletteItem.fromId(id);
    }

    public boolean isGameItem(ItemStack stack) {
        return identify(stack) != null;
    }
}
