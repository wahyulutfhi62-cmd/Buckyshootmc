package com.example.buckshot.command;

import com.example.buckshot.arena.ArenaManager;
import com.example.buckshot.game.RouletteGame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BuckshotCommand implements CommandExecutor, TabCompleter {
    private static final List<String> PLAY_SUBCOMMANDS = List.of("join", "leave", "start", "status");
    private static final List<String> ADMIN_SUBCOMMANDS = List.of("stop", "setlobby", "addseat", "clearseats", "seats");

    private final RouletteGame game;
    private final ArenaManager arenaManager;

    public BuckshotCommand(RouletteGame game, ArenaManager arenaManager) {
        this.game = game;
        this.arenaManager = arenaManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Perintah ini hanya bisa dijalankan oleh pemain.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            player.sendMessage(Component.text("Gunakan: /" + label + " <join|leave|start|stop|status|setlobby|addseat|clearseats|seats>", NamedTextColor.YELLOW));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "join" -> game.join(player);
            case "leave" -> game.leave(player);
            case "start" -> game.start(player);
            case "status" -> game.sendStatus(player);
            case "stop" -> {
                if (!checkAdmin(player)) return true;
                game.stop("Permainan dihentikan oleh " + player.getName() + ".");
            }
            case "setlobby" -> {
                if (!checkAdmin(player)) return true;
                arenaManager.setLobby(player.getLocation());
                player.sendMessage(Component.text("Lokasi lobi Buckshot Roulette berhasil disimpan!", NamedTextColor.GREEN));
            }
            case "addseat" -> {
                if (!checkAdmin(player)) return true;
                int seatNum = arenaManager.addSeat(player.getLocation());
                player.sendMessage(Component.text("Kursi arena #" + seatNum + " berhasil ditambahkan di posisi kamu!", NamedTextColor.GREEN));
            }
            case "clearseats" -> {
                if (!checkAdmin(player)) return true;
                arenaManager.clearSeats();
                player.sendMessage(Component.text("Semua kursi arena berhasil dihapus.", NamedTextColor.YELLOW));
            }
            case "seats" -> {
                if (!checkAdmin(player)) return true;
                player.sendMessage(Component.text("Total kursi arena terpasang: " + arenaManager.getSeatCount(), NamedTextColor.AQUA));
            }
            default -> player.sendMessage(Component.text("Sub-perintah tidak dikenal. Gunakan: /" + label + " <join|leave|start|stop|status>", NamedTextColor.RED));
        }
        return true;
    }

    private boolean checkAdmin(Player player) {
        if (!player.hasPermission("buckshot.admin")) {
            player.sendMessage(Component.text("Kamu tidak punya izin (buckshot.admin) untuk perintah ini.", NamedTextColor.RED));
            return false;
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            java.util.ArrayList<String> options = new java.util.ArrayList<>(PLAY_SUBCOMMANDS);
            if (sender.hasPermission("buckshot.admin")) {
                options.addAll(ADMIN_SUBCOMMANDS);
            }
            return options.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
