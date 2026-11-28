package com.example.buckshot.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class ArenaManager {
    private final JavaPlugin plugin;
    private final List<Location> seats = new ArrayList<>();
    private final Map<UUID, ArmorStand> activeSeats = new HashMap<>();
    private final Map<UUID, Location> previousLocations = new HashMap<>();
    private Location lobbyLocation;

    public ArenaManager(JavaPlugin plugin) {
        this.plugin = plugin;
        loadFromConfig();
    }

    public void loadFromConfig() {
        seats.clear();
        lobbyLocation = deserializeLocation(plugin.getConfig().getConfigurationSection("arena.lobby"));

        List<Map<?, ?>> rawSeats = plugin.getConfig().getMapList("arena.seats");
        for (Map<?, ?> map : rawSeats) {
            Location loc = deserializeLocationMap(map);
            if (loc != null) {
                seats.add(loc);
            }
        }
    }

    public void setLobby(Location location) {
        this.lobbyLocation = location.clone();
        plugin.getConfig().set("arena.lobby", serializeLocation(location));
        plugin.saveConfig();
    }

    public int addSeat(Location location) {
        Location copy = location.clone();
        seats.add(copy);
        saveSeats();
        return seats.size();
    }

    public void clearSeats() {
        seats.clear();
        saveSeats();
    }

    public int getSeatCount() {
        return seats.size();
    }

    public boolean hasSeats() {
        return !seats.isEmpty();
    }

    public boolean isSeated(Player player) {
        return activeSeats.containsKey(player.getUniqueId());
    }

    public boolean isSeatEntity(Entity entity) {
        return entity instanceof ArmorStand stand && activeSeats.containsValue(stand);
    }

    public void seatPlayer(Player player, int seatIndex) {
        if (seatIndex < 0 || seatIndex >= seats.size()) return;

        Location seatLoc = seats.get(seatIndex);
        if (seatLoc.getWorld() == null) return;

        previousLocations.putIfAbsent(player.getUniqueId(), player.getLocation().clone());
        player.teleport(seatLoc);

        Location standLoc = seatLoc.clone().subtract(0, 0.2, 0);
        ArmorStand stand = seatLoc.getWorld().spawn(standLoc, ArmorStand.class, as -> {
            as.setInvisible(true);
            as.setInvulnerable(true);
            as.setGravity(false);
            as.setMarker(true);
            as.setSilent(true);
            as.setPersistent(false);
        });

        stand.addPassenger(player);
        activeSeats.put(player.getUniqueId(), stand);
    }

    public void unseatPlayer(Player player) {
        UUID id = player.getUniqueId();
        ArmorStand stand = activeSeats.remove(id);
        if (stand != null) {
            stand.eject();
            stand.remove();
        }

        Location returnLoc = lobbyLocation != null ? lobbyLocation : previousLocations.remove(id);
        previousLocations.remove(id);
        if (returnLoc != null && returnLoc.getWorld() != null && player.isOnline()) {
            player.teleport(returnLoc);
        }
    }

    public void unseatAll() {
        for (UUID id : new ArrayList<>(activeSeats.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                unseatPlayer(p);
            } else {
                ArmorStand stand = activeSeats.remove(id);
                if (stand != null) stand.remove();
                previousLocations.remove(id);
            }
        }
        activeSeats.clear();
        previousLocations.clear();
    }

    private void saveSeats() {
        List<Map<String, Object>> serialized = new ArrayList<>();
        for (Location loc : seats) {
            serialized.add(serializeLocation(loc));
        }
        plugin.getConfig().set("arena.seats", serialized);
        plugin.saveConfig();
    }

    private Map<String, Object> serializeLocation(Location loc) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("world", loc.getWorld().getName());
        map.put("x", loc.getX());
        map.put("y", loc.getY());
        map.put("z", loc.getZ());
        map.put("yaw", (double) loc.getYaw());
        map.put("pitch", (double) loc.getPitch());
        return map;
    }

    private Location deserializeLocation(ConfigurationSection sec) {
        if (sec == null) return null;
        String worldName = sec.getString("world");
        if (worldName == null) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        return new Location(
                world,
                sec.getDouble("x"),
                sec.getDouble("y"),
                sec.getDouble("z"),
                (float) sec.getDouble("yaw"),
                (float) sec.getDouble("pitch")
        );
    }

    private Location deserializeLocationMap(Map<?, ?> map) {
        Object worldObj = map.get("world");
        if (!(worldObj instanceof String worldName)) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        double x = toDouble(map.get("x"));
        double y = toDouble(map.get("y"));
        double z = toDouble(map.get("z"));
        float yaw = (float) toDouble(map.get("yaw"));
        float pitch = (float) toDouble(map.get("pitch"));
        return new Location(world, x, y, z, yaw, pitch);
    }

    private double toDouble(Object obj) {
        return obj instanceof Number num ? num.doubleValue() : 0.0;
    }
}
