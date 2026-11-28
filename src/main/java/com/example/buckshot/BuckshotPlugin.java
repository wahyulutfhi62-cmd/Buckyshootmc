package com.example.buckshot;

import com.example.buckshot.arena.ArenaManager;
import com.example.buckshot.command.BuckshotCommand;
import com.example.buckshot.game.RouletteGame;
import com.example.buckshot.item.ItemFactory;
import com.example.buckshot.listener.GameListener;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class BuckshotPlugin extends JavaPlugin {
    private ArenaManager arenaManager;
    private RouletteGame game;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        ItemFactory itemFactory = new ItemFactory(this);
        this.arenaManager = new ArenaManager(this);
        this.game = new RouletteGame(this, itemFactory, arenaManager);

        getServer().getPluginManager().registerEvents(new GameListener(game, itemFactory, arenaManager), this);

        PluginCommand cmd = getCommand("buckshot");
        if (cmd != null) {
            BuckshotCommand executor = new BuckshotCommand(game, arenaManager);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        getLogger().info("BuckshotRoulette untuk Paper 26.3 telah aktif!");
    }

    @Override
    public void onDisable() {
        if (game != null) {
            game.stop("Plugin dinonaktifkan.");
        }
        if (arenaManager != null) {
            arenaManager.unseatAll();
        }
        getLogger().info("BuckshotRoulette telah dinonaktifkan.");
    }
}
