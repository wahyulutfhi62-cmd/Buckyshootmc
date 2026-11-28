package com.example.buckshot.gui;

import com.example.buckshot.game.RouletteItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class TargetGui {

    public static void open(Player viewer, RouletteItem item, List<Player> activePlayers, Map<UUID, Integer> healthMap, Set<UUID> handcuffed) {
        TargetGuiHolder holder = new TargetGuiHolder(item);
        Component title = Component.text("Pilih Target: " + item.getDisplayName(), NamedTextColor.DARK_RED, TextDecoration.BOLD);
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.setInventory(inv);

        int slot = 10;

        if (item == RouletteItem.SHOTGUN) {
            int selfHp = healthMap.getOrDefault(viewer.getUniqueId(), 0);
            ItemStack selfHead = createPlayerHead(
                    viewer,
                    Component.text("Tembak Diri Sendiri", NamedTextColor.AQUA, TextDecoration.BOLD),
                    List.of(
                            Component.text("HP Kamu: " + "♥".repeat(selfHp), NamedTextColor.RED).decoration(TextDecoration.ITALIC, false),
                            Component.text("Jika BLANK, kamu dapat giliran lagi!", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
                    )
            );
            inv.setItem(slot, selfHead);
            holder.registerTarget(slot, viewer.getUniqueId());
            slot++;
        }

        for (Player target : activePlayers) {
            if (target.getUniqueId().equals(viewer.getUniqueId())) continue;
            if (slot >= 26) break;

            int hp = healthMap.getOrDefault(target.getUniqueId(), 0);
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("HP: " + "♥".repeat(hp), NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
            if (handcuffed.contains(target.getUniqueId())) {
                lore.add(Component.text("[Sedang Diborgol]", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false));
            }
            lore.add(Component.text("Klik untuk memilih " + target.getName(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));

            ItemStack head = createPlayerHead(
                    target,
                    Component.text(target.getName(), NamedTextColor.YELLOW, TextDecoration.BOLD),
                    lore
            );
            inv.setItem(slot, head);
            holder.registerTarget(slot, target.getUniqueId());
            slot++;
        }

        viewer.openInventory(inv);
    }

    private static ItemStack createPlayerHead(Player target, Component displayName, List<Component> lore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD, 1);
        if (head.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(target);
            meta.displayName(displayName.decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
            head.setItemMeta(meta);
        }
        return head;
    }

    public static class TargetGuiHolder implements InventoryHolder {
        private final RouletteItem item;
        private final Map<Integer, UUID> slotTargets = new HashMap<>();
        private Inventory inventory;

        public TargetGuiHolder(RouletteItem item) {
            this.item = item;
        }

        public RouletteItem getItem() {
            return item;
        }

        public void registerTarget(int slot, UUID targetId) {
            slotTargets.put(slot, targetId);
        }

        public UUID getTarget(int slot) {
            return slotTargets.get(slot);
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }
}
