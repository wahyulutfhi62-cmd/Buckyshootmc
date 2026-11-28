package com.example.buckshot.game;

import com.example.buckshot.arena.ArenaManager;
import com.example.buckshot.gui.TargetGui;
import com.example.buckshot.item.ItemFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

public class RouletteGame {
    private static final int SHOTGUN_SLOT = 0;

    private final JavaPlugin plugin;
    private final ItemFactory itemFactory;
    private final ArenaManager arenaManager;
    private final Random random = new Random();

    private final List<UUID> lobby = new ArrayList<>();
    private final List<UUID> turnOrder = new ArrayList<>();
    private final Map<UUID, Integer> health = new HashMap<>();
    private final Map<UUID, ItemStack[]> savedInventories = new HashMap<>();
    private final Set<UUID> handcuffed = new HashSet<>();
    private final Deque<ShellType> magazine = new ArrayDeque<>();

    private int currentTurnIndex = 0;
    private int roundNumber = 0;
    private int damageMultiplier = 1;
    private boolean running = false;
    private BukkitTask hudTask;

    public RouletteGame(JavaPlugin plugin, ItemFactory itemFactory, ArenaManager arenaManager) {
        this.plugin = plugin;
        this.itemFactory = itemFactory;
        this.arenaManager = arenaManager;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isInGame(Player player) {
        return lobby.contains(player.getUniqueId()) || turnOrder.contains(player.getUniqueId());
    }

    public boolean isActivePlayer(Player player) {
        return running && turnOrder.contains(player.getUniqueId());
    }

    public boolean isCurrentTurn(Player player) {
        return running && !turnOrder.isEmpty() && turnOrder.get(currentTurnIndex).equals(player.getUniqueId());
    }

    public void openTargetGui(Player player, RouletteItem item) {
        if (!running || !isCurrentTurn(player)) {
            player.sendMessage(Component.text("Bukan giliran kamu!", NamedTextColor.RED));
            return;
        }
        List<Player> activePlayers = new ArrayList<>();
        for (UUID id : turnOrder) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                activePlayers.add(p);
            }
        }
        TargetGui.open(player, item, activePlayers, health, handcuffed);
    }

    public void join(Player player) {
        if (running) {
            player.sendMessage(Component.text("Permainan sedang berlangsung! Tunggu ronde selesai.", NamedTextColor.RED));
            return;
        }
        int maxPlayers = plugin.getConfig().getInt("game.max-players", 8);
        if (arenaManager.hasSeats()) {
            maxPlayers = Math.min(maxPlayers, arenaManager.getSeatCount());
        }
        if (lobby.contains(player.getUniqueId())) {
            player.sendMessage(Component.text("Kamu sudah berada di lobi Buckshot Roulette.", NamedTextColor.YELLOW));
            return;
        }
        if (lobby.size() >= maxPlayers) {
            player.sendMessage(Component.text("Lobi penuh (" + maxPlayers + " pemain).", NamedTextColor.RED));
            return;
        }
        lobby.add(player.getUniqueId());
        broadcastLobby(Component.text(player.getName() + " bergabung ke Buckshot Roulette (" + lobby.size() + "/" + maxPlayers + ").", NamedTextColor.GREEN));
    }

    public void leave(Player player) {
        UUID id = player.getUniqueId();
        if (!running) {
            if (lobby.remove(id)) {
                player.sendMessage(Component.text("Kamu keluar dari lobi Buckshot Roulette.", NamedTextColor.YELLOW));
                broadcastLobby(Component.text(player.getName() + " keluar dari lobi.", NamedTextColor.GRAY));
            } else {
                player.sendMessage(Component.text("Kamu tidak sedang berada di lobi.", NamedTextColor.RED));
            }
            return;
        }

        if (!turnOrder.contains(id)) {
            player.sendMessage(Component.text("Kamu tidak sedang bermain.", NamedTextColor.RED));
            return;
        }

        boolean wasCurrentTurn = isCurrentTurn(player);
        restoreInventory(player);
        arenaManager.unseatPlayer(player);
        removeActivePlayer(id, player.getName() + " meninggalkan permainan!");

        if (!checkWinCondition() && wasCurrentTurn && !turnOrder.isEmpty()) {
            if (currentTurnIndex >= turnOrder.size()) {
                currentTurnIndex = 0;
            }
            giveShotgunToCurrentTurn();
            announceTurn();
        }
    }

    public void start(Player initiator) {
        if (running) {
            initiator.sendMessage(Component.text("Permainan sudah berjalan!", NamedTextColor.RED));
            return;
        }
        int minPlayers = plugin.getConfig().getInt("game.min-players", 2);
        lobby.removeIf(id -> Bukkit.getPlayer(id) == null);

        if (lobby.size() < minPlayers) {
            initiator.sendMessage(Component.text("Minimal " + minPlayers + " pemain untuk memulai (sekarang: " + lobby.size() + ").", NamedTextColor.RED));
            return;
        }
        if (arenaManager.hasSeats() && lobby.size() > arenaManager.getSeatCount()) {
            initiator.sendMessage(Component.text("Jumlah kursi arena (" + arenaManager.getSeatCount()
                    + ") kurang untuk " + lobby.size() + " pemain! Tambahkan kursi dengan /buckshot addseat.", NamedTextColor.RED));
            return;
        }

        int maxHealth = plugin.getConfig().getInt("game.max-health", 4);
        turnOrder.clear();
        health.clear();
        handcuffed.clear();
        savedInventories.clear();

        turnOrder.addAll(lobby);
        Collections.shuffle(turnOrder, random);

        for (int i = 0; i < turnOrder.size(); i++) {
            UUID id = turnOrder.get(i);
            health.put(id, maxHealth);
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                savedInventories.put(id, p.getInventory().getContents().clone());
                p.getInventory().clear();
                if (arenaManager.hasSeats()) {
                    arenaManager.seatPlayer(p, i);
                }
            }
        }

        running = true;
        roundNumber = 0;
        currentTurnIndex = 0;
        damageMultiplier = 1;

        startHudTask();
        broadcastGame(Component.text("=== BUCKSHOT ROULETTE DIMULAI! ===", NamedTextColor.GOLD, TextDecoration.BOLD));
        loadNextRound();
    }

    public void stop(String reason) {
        if (!running) {
            lobby.clear();
            return;
        }
        running = false;
        stopHudTask();

        broadcastGame(Component.text(reason, NamedTextColor.YELLOW));
        for (UUID id : new ArrayList<>(savedInventories.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.closeInventory();
                restoreInventory(p);
            }
        }
        arenaManager.unseatAll();

        savedInventories.clear();
        turnOrder.clear();
        health.clear();
        handcuffed.clear();
        magazine.clear();
        lobby.clear();
    }

    public void sendStatus(Player viewer) {
        if (!running) {
            viewer.sendMessage(Component.text("Status: Menunggu di lobi (" + lobby.size() + " pemain).", NamedTextColor.YELLOW));
            for (UUID id : lobby) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    viewer.sendMessage(Component.text(" - " + p.getName(), NamedTextColor.GRAY));
                }
            }
            return;
        }

        viewer.sendMessage(Component.text("=== Status Ronde #" + roundNumber + " (Sisa peluru: " + magazine.size() + ") ===", NamedTextColor.GOLD));
        for (int i = 0; i < turnOrder.size(); i++) {
            UUID id = turnOrder.get(i);
            Player p = Bukkit.getPlayer(id);
            String name = p != null ? p.getName() : "Offline";
            int hp = health.getOrDefault(id, 0);
            String turnMarker = (i == currentTurnIndex) ? " [GILIRAN]" : "";
            String cuffMarker = handcuffed.contains(id) ? " [DIBORGOL]" : "";
            viewer.sendMessage(Component.text(" - " + name + ": " + hp + " HP" + turnMarker + cuffMarker,
                    i == currentTurnIndex ? NamedTextColor.YELLOW : NamedTextColor.WHITE));
        }
    }

    public void loadNextRound() {
        roundNumber++;
        magazine.clear();
        damageMultiplier = 1;

        int minShells = Math.max(2, plugin.getConfig().getInt("game.min-shells", 3));
        int maxShells = Math.max(minShells, plugin.getConfig().getInt("game.max-shells", 8));
        int totalShells = minShells + random.nextInt(maxShells - minShells + 1);
        int liveCount = 1 + random.nextInt(totalShells - 1);
        int blankCount = totalShells - liveCount;

        List<ShellType> shells = new ArrayList<>();
        for (int i = 0; i < liveCount; i++) shells.add(ShellType.LIVE);
        for (int i = 0; i < blankCount; i++) shells.add(ShellType.BLANK);
        Collections.shuffle(shells, random);
        magazine.addAll(shells);

        distributeTacticalItems();

        Component titleMain = Component.text("RONDE " + roundNumber, NamedTextColor.GOLD, TextDecoration.BOLD);
        Component titleSub = Component.text(liveCount + " LIVE", NamedTextColor.RED)
                .append(Component.text("  |  ", NamedTextColor.GRAY))
                .append(Component.text(blankCount + " BLANK", NamedTextColor.AQUA));
        Title title = Title.title(titleMain, titleSub,
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500)));

        for (UUID id : turnOrder) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.showTitle(title);
                p.playSound(p.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 1f, 0.9f);
            }
        }

        broadcastGame(Component.text("Ronde #" + roundNumber + " dimulai! Peluru di chamber: ", NamedTextColor.GOLD)
                .append(Component.text(liveCount + " LIVE", NamedTextColor.RED))
                .append(Component.text(" & ", NamedTextColor.GRAY))
                .append(Component.text(blankCount + " BLANK", NamedTextColor.AQUA)));

        giveShotgunToCurrentTurn();
        announceTurn();
    }

    public void shoot(Player shooter, Player target) {
        if (!running || !isCurrentTurn(shooter)) {
            shooter.sendMessage(Component.text("Bukan giliran kamu!", NamedTextColor.RED));
            return;
        }
        if (!isActivePlayer(target)) {
            shooter.sendMessage(Component.text("Target bukan pemain aktif di game ini.", NamedTextColor.RED));
            return;
        }
        if (magazine.isEmpty()) {
            loadNextRound();
            return;
        }

        ShellType shell = magazine.poll();
        boolean selfShot = shooter.getUniqueId().equals(target.getUniqueId());

        if (shell == ShellType.LIVE) {
            int dmg = damageMultiplier;
            int newHp = Math.max(0, health.getOrDefault(target.getUniqueId(), 0) - dmg);
            health.put(target.getUniqueId(), newHp);

            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.2f);
            target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation().add(0, 1.2, 0), 3);

            broadcastGame(Component.text(shooter.getName() + " menembak " + (selfShot ? "DIRINYA SENDIRI" : target.getName())
                    + " -> LIVE! (-" + dmg + " HP, sisa: " + newHp + ")", NamedTextColor.RED, TextDecoration.BOLD));

            damageMultiplier = 1;
            if (newHp <= 0) {
                target.closeInventory();
                restoreInventory(target);
                arenaManager.unseatPlayer(target);
                removeActivePlayer(target.getUniqueId(), target.getName() + " tereliminasi!");
            }

            if (checkWinCondition()) return;

            if (magazine.isEmpty()) {
                advanceTurnWithoutReloadCheck();
                loadNextRound();
            } else {
                advanceTurn();
            }
        } else {
            shooter.getWorld().playSound(shooter.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 1f, 1.6f);
            shooter.getWorld().spawnParticle(Particle.SMOKE, target.getLocation().add(0, 1.4, 0), 8, 0.2, 0.2, 0.2, 0.02);

            broadcastGame(Component.text(shooter.getName() + " menembak " + (selfShot ? "DIRINYA SENDIRI" : target.getName())
                    + " -> BLANK!", NamedTextColor.AQUA));

            damageMultiplier = 1;

            if (magazine.isEmpty()) {
                if (!selfShot) {
                    advanceTurnWithoutReloadCheck();
                }
                loadNextRound();
                return;
            }

            if (selfShot) {
                broadcastGame(Component.text(shooter.getName() + " beruntung! Dapat giliran lagi.", NamedTextColor.GREEN));
                announceTurn();
            } else {
                advanceTurn();
            }
        }
    }

    public boolean useTacticalItem(Player user, RouletteItem item, Player target) {
        if (!running || !isCurrentTurn(user)) {
            user.sendMessage(Component.text("Item hanya bisa dipakai saat giliran kamu!", NamedTextColor.RED));
            return false;
        }

        int maxHealth = plugin.getConfig().getInt("game.max-health", 4);

        return switch (item) {
            case MAGNIFYING_GLASS -> {
                ShellType next = magazine.peek();
                if (next == null) yield false;
                user.playSound(user.getLocation(), Sound.ITEM_SPYGLASS_USE, 1f, 1.1f);
                user.sendMessage(Component.text("[Kaca Pembesar] Peluru paling depan adalah: ", NamedTextColor.YELLOW)
                        .append(Component.text(next.name(), next == ShellType.LIVE ? NamedTextColor.RED : NamedTextColor.AQUA, TextDecoration.BOLD)));
                broadcastGame(Component.text(user.getName() + " mengintip isi chamber dengan Kaca Pembesar...", NamedTextColor.GRAY));
                yield true;
            }
            case HANDSAW -> {
                if (damageMultiplier >= 2) {
                    user.sendMessage(Component.text("Laras shotgun sudah digergaji!", NamedTextColor.RED));
                    yield false;
                }
                damageMultiplier = 2;
                user.getWorld().playSound(user.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 1f, 1.2f);
                user.getWorld().spawnParticle(Particle.CRIT, user.getLocation().add(0, 1.2, 0), 12, 0.3, 0.3, 0.3, 0.1);
                broadcastGame(Component.text(user.getName() + " menggergaji laras! Tembakan berikutnya 2x damage!", NamedTextColor.GOLD, TextDecoration.BOLD));
                yield true;
            }
            case CIGARETTE -> {
                int currentHp = health.getOrDefault(user.getUniqueId(), 0);
                if (currentHp >= maxHealth) {
                    user.sendMessage(Component.text("HP kamu sudah penuh (" + maxHealth + ")!", NamedTextColor.RED));
                    yield false;
                }
                int newHp = currentHp + 1;
                health.put(user.getUniqueId(), newHp);
                user.getWorld().playSound(user.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
                user.getWorld().spawnParticle(Particle.HEART, user.getLocation().add(0, 1.8, 0), 5, 0.3, 0.2, 0.3, 0.05);
                broadcastGame(Component.text(user.getName() + " merokok (+1 HP, sekarang: " + newHp + "/" + maxHealth + ")", NamedTextColor.GREEN));
                yield true;
            }
            case BEER -> {
                ShellType ejected = magazine.poll();
                if (ejected == null) yield false;
                user.getWorld().playSound(user.getLocation(), Sound.ENTITY_PLAYER_BURP, 1f, 1.0f);
                broadcastGame(Component.text(user.getName() + " meminum Bir dan membuang peluru: ", NamedTextColor.AQUA)
                        .append(Component.text(ejected.name(), ejected == ShellType.LIVE ? NamedTextColor.RED : NamedTextColor.AQUA, TextDecoration.BOLD)));
                if (magazine.isEmpty()) {
                    loadNextRound();
                }
                yield true;
            }
            case INVERTER -> {
                ShellType top = magazine.poll();
                if (top == null) yield false;
                magazine.addFirst(top == ShellType.LIVE ? ShellType.BLANK : ShellType.LIVE);
                user.getWorld().playSound(user.getLocation(), Sound.BLOCK_COMPARATOR_CLICK, 1f, 1.4f);
                broadcastGame(Component.text(user.getName() + " memakai Inverter! Peluru paling depan dibalik.", NamedTextColor.DARK_PURPLE));
                yield true;
            }
            case HANDCUFFS -> {
                if (target == null || !isActivePlayer(target) || target.equals(user)) {
                    user.sendMessage(Component.text("Pilih pemain lawan untuk diborgol!", NamedTextColor.RED));
                    yield false;
                }
                if (handcuffed.contains(target.getUniqueId())) {
                    user.sendMessage(Component.text(target.getName() + " sudah diborgol!", NamedTextColor.RED));
                    yield false;
                }
                handcuffed.add(target.getUniqueId());
                target.getWorld().playSound(target.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1f, 0.8f);
                broadcastGame(Component.text(user.getName() + " memborgol " + target.getName() + "! Giliran berikutnya dilewati.", NamedTextColor.LIGHT_PURPLE));
                yield true;
            }
            case ADRENALINE -> {
                if (target == null || !isActivePlayer(target) || target.equals(user)) {
                    user.sendMessage(Component.text("Pilih pemain lawan untuk mencuri item!", NamedTextColor.RED));
                    yield false;
                }
                yield stealRandomItem(user, target);
            }
            default -> false;
        };
    }

    private boolean stealRandomItem(Player thief, Player victim) {
        PlayerInventory inv = victim.getInventory();
        List<Integer> stealableSlots = new ArrayList<>();

        for (int slot = 0; slot < inv.getSize(); slot++) {
            ItemStack stack = inv.getItem(slot);
            RouletteItem type = itemFactory.identify(stack);
            if (type != null && type.isTactical()) {
                stealableSlots.add(slot);
            }
        }

        if (stealableSlots.isEmpty()) {
            thief.sendMessage(Component.text(victim.getName() + " tidak punya item taktis untuk dicuri!", NamedTextColor.RED));
            return false;
        }

        int chosenSlot = stealableSlots.get(random.nextInt(stealableSlots.size()));
        ItemStack stolenStack = inv.getItem(chosenSlot);
        if (stolenStack == null) return false;

        RouletteItem stolenType = itemFactory.identify(stolenStack);
        if (stolenStack.getAmount() > 1) {
            stolenStack.setAmount(stolenStack.getAmount() - 1);
        } else {
            inv.setItem(chosenSlot, null);
        }

        thief.getInventory().addItem(itemFactory.create(stolenType));
        thief.getWorld().playSound(thief.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.4f);
        broadcastGame(Component.text(thief.getName() + " memakai Adrenalin dan mencuri " + stolenType.getDisplayName()
                + " milik " + victim.getName() + "!", NamedTextColor.DARK_AQUA));
        return true;
    }

    private void distributeTacticalItems() {
        int itemsPerRound = plugin.getConfig().getInt("game.items-per-round", 2);
        int maxItems = plugin.getConfig().getInt("game.max-items-per-player", 8);

        for (UUID id : turnOrder) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;

            int currentCount = countTacticalItems(p);
            int toGive = Math.min(itemsPerRound, Math.max(0, maxItems - currentCount));
            for (int i = 0; i < toGive; i++) {
                RouletteItem item = RouletteItem.randomTactical(random);
                p.getInventory().addItem(itemFactory.create(item));
            }
        }
    }

    private int countTacticalItems(Player p) {
        int count = 0;
        for (ItemStack stack : p.getInventory().getContents()) {
            RouletteItem type = itemFactory.identify(stack);
            if (type != null && type.isTactical()) {
                count += stack.getAmount();
            }
        }
        return count;
    }

    private void giveShotgunToCurrentTurn() {
        for (UUID id : turnOrder) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            removeShotgun(p);
        }

        if (turnOrder.isEmpty()) return;
        Player active = Bukkit.getPlayer(turnOrder.get(currentTurnIndex));
        if (active != null) {
            active.getInventory().setItem(SHOTGUN_SLOT, itemFactory.create(RouletteItem.SHOTGUN));
            active.getInventory().setHeldItemSlot(SHOTGUN_SLOT);
        }
    }

    private void removeShotgun(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (itemFactory.identify(inv.getItem(i)) == RouletteItem.SHOTGUN) {
                inv.setItem(i, null);
            }
        }
    }

    private void advanceTurn() {
        advanceTurnWithoutReloadCheck();
        giveShotgunToCurrentTurn();
        announceTurn();
    }

    private void advanceTurnWithoutReloadCheck() {
        if (turnOrder.isEmpty()) return;
        int guard = 0;
        while (guard < turnOrder.size() + 1) {
            guard++;
            currentTurnIndex = (currentTurnIndex + 1) % turnOrder.size();
            UUID nextId = turnOrder.get(currentTurnIndex);
            if (handcuffed.remove(nextId)) {
                Player skipped = Bukkit.getPlayer(nextId);
                if (skipped != null) {
                    broadcastGame(Component.text(skipped.getName() + " diborgol! Gilirannya dilewati.", NamedTextColor.LIGHT_PURPLE));
                }
                continue;
            }
            break;
        }
    }

    private void removeActivePlayer(UUID id, String message) {
        int removedIdx = turnOrder.indexOf(id);
        if (removedIdx == -1) return;

        turnOrder.remove(removedIdx);
        handcuffed.remove(id);
        if (removedIdx < currentTurnIndex) {
            currentTurnIndex--;
        }
        if (!turnOrder.isEmpty() && currentTurnIndex >= turnOrder.size()) {
            currentTurnIndex = 0;
        }
        broadcastGame(Component.text(message, NamedTextColor.DARK_RED));
    }

    private boolean checkWinCondition() {
        if (turnOrder.size() <= 1) {
            String winMsg = "Permainan selesai tanpa pemenang.";
            if (turnOrder.size() == 1) {
                Player winner = Bukkit.getPlayer(turnOrder.get(0));
                if (winner != null) {
                    winMsg = "PEMENANG BUCKSHOT ROULETTE: " + winner.getName() + "!";
                    winner.getWorld().playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                }
            }
            stop(winMsg);
            return true;
        }
        return false;
    }

    private void restoreInventory(Player player) {
        ItemStack[] saved = savedInventories.remove(player.getUniqueId());
        if (saved != null) {
            player.getInventory().setContents(saved);
        }
    }

    private void announceTurn() {
        if (turnOrder.isEmpty()) return;
        Player current = Bukkit.getPlayer(turnOrder.get(currentTurnIndex));
        if (current != null) {
            broadcastGame(Component.text("Giliran: ", NamedTextColor.YELLOW)
                    .append(Component.text(current.getName(), NamedTextColor.WHITE, TextDecoration.BOLD))
                    .append(Component.text(" (Sisa peluru: " + magazine.size() + ")", NamedTextColor.GRAY)));
        }
    }

    private void startHudTask() {
        stopHudTask();
        hudTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!running || turnOrder.isEmpty()) return;

            Player current = Bukkit.getPlayer(turnOrder.get(currentTurnIndex));
            String turnName = current != null ? current.getName() : "-";

            Component hud = Component.text("Giliran: " + turnName + " | ", NamedTextColor.GOLD);
            for (int i = 0; i < turnOrder.size(); i++) {
                UUID id = turnOrder.get(i);
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                int hp = health.getOrDefault(id, 0);
                hud = hud.append(Component.text(p.getName() + " ", NamedTextColor.WHITE))
                        .append(Component.text("♥".repeat(hp), NamedTextColor.RED));
                if (i < turnOrder.size() - 1) {
                    hud = hud.append(Component.text("  ", NamedTextColor.GRAY));
                }
            }

            for (UUID id : turnOrder) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    p.sendActionBar(hud);
                }
            }
        }, 0L, 20L);
    }

    private void stopHudTask() {
        if (hudTask != null) {
            hudTask.cancel();
            hudTask = null;
        }
    }

    private void broadcastLobby(Component msg) {
        for (UUID id : lobby) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.sendMessage(msg);
        }
    }

    private void broadcastGame(Component msg) {
        Set<UUID> recipients = new HashSet<>(health.keySet());
        recipients.addAll(turnOrder);
        for (UUID id : recipients) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.sendMessage(msg);
        }
    }
}
