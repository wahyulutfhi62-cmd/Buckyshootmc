package com.example.buckshot.listener;

import com.example.buckshot.arena.ArenaManager;
import com.example.buckshot.game.RouletteGame;
import com.example.buckshot.game.RouletteItem;
import com.example.buckshot.gui.TargetGui;
import com.example.buckshot.item.ItemFactory;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.UUID;

public class GameListener implements Listener {
    private final RouletteGame game;
    private final ItemFactory itemFactory;
    private final ArenaManager arenaManager;

    public GameListener(RouletteGame game, ItemFactory itemFactory, ArenaManager arenaManager) {
        this.game = game;
        this.itemFactory = itemFactory;
        this.arenaManager = arenaManager;
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Player target)) return;

        Player player = event.getPlayer();
        if (!game.isActivePlayer(player)) return;

        ItemStack held = player.getInventory().getItemInMainHand();
        RouletteItem type = itemFactory.identify(held);
        if (type == null) return;

        event.setCancelled(true);

        if (type == RouletteItem.SHOTGUN) {
            game.shoot(player, target);
        } else if (type == RouletteItem.HANDCUFFS || type == RouletteItem.ADRENALINE) {
            if (game.useTacticalItem(player, type, target)) {
                consumeOne(player, held);
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!event.getAction().isRightClick()) return;

        Player player = event.getPlayer();
        if (!game.isActivePlayer(player)) return;

        ItemStack held = player.getInventory().getItemInMainHand();
        RouletteItem type = itemFactory.identify(held);
        if (type == null) return;

        event.setCancelled(true);

        if (type == RouletteItem.SHOTGUN || type == RouletteItem.HANDCUFFS || type == RouletteItem.ADRENALINE) {
            game.openTargetGui(player, type);
            return;
        }

        if (game.useTacticalItem(player, type, null)) {
            consumeOne(player, held);
        }
    }

    @EventHandler
    public void onTargetGuiClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TargetGui.TargetGuiHolder holder)) return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!game.isActivePlayer(player)) {
            player.closeInventory();
            return;
        }

        UUID targetId = holder.getTarget(event.getRawSlot());
        if (targetId == null) return;

        Player target = Bukkit.getPlayer(targetId);
        player.closeInventory();
        if (target == null || !target.isOnline()) return;

        RouletteItem actionItem = holder.getItem();
        if (actionItem == RouletteItem.SHOTGUN) {
            game.shoot(player, target);
        } else if (actionItem == RouletteItem.HANDCUFFS || actionItem == RouletteItem.ADRENALINE) {
            if (consumeItemType(player, actionItem)) {
                if (!game.useTacticalItem(player, actionItem, target)) {
                    player.getInventory().addItem(itemFactory.create(actionItem));
                }
            }
        }
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (game.isActivePlayer(player) && arenaManager.isSeatEntity(event.getDismounted())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDropItem(PlayerDropItemEvent event) {
        if (game.isActivePlayer(event.getPlayer()) && itemFactory.isGameItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (game.isInGame(event.getPlayer())) {
            game.leave(event.getPlayer());
        }
    }

    private void consumeOne(Player player, ItemStack held) {
        if (held.getAmount() > 1) {
            held.setAmount(held.getAmount() - 1);
        } else {
            player.getInventory().setItemInMainHand(null);
        }
    }

    private boolean consumeItemType(Player player, RouletteItem type) {
        PlayerInventory inv = player.getInventory();
        ItemStack mainHand = inv.getItemInMainHand();
        if (itemFactory.identify(mainHand) == type) {
            consumeOne(player, mainHand);
            return true;
        }
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (itemFactory.identify(stack) == type) {
                if (stack.getAmount() > 1) {
                    stack.setAmount(stack.getAmount() - 1);
                } else {
                    inv.setItem(i, null);
                }
                return true;
            }
        }
        return false;
    }
}
