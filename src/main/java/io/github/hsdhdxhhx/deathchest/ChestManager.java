package io.github.hsdhdxhhx.deathchest;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.type.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ChestManager {

    private static final BlockFace[] ADJACENT_FACES = {
            BlockFace.NORTH,
            BlockFace.SOUTH,
            BlockFace.EAST,
            BlockFace.WEST,
            BlockFace.UP,
            BlockFace.DOWN
    };

    private final DeathChestLitePlugin plugin;
    private final File storageFile;
    private final Map<String, DeathChestData> chests = new HashMap<>();

    private Material containerType = Material.BARREL;
    private long protectionSeconds = 300L;
    private long expireSeconds = 1800L;
    private boolean dropItemsOnExpire = true;
    private int searchRadius = 5;
    private Set<String> disabledWorlds = new HashSet<>();

    public ChestManager(DeathChestLitePlugin plugin) {
        this.plugin = plugin;
        this.storageFile = new File(plugin.getDataFolder(), "chests.yml");
        reloadConfigValues();
    }

    public void reloadConfigValues() {
        FileConfiguration config = plugin.getConfig();

        String rawType = config.getString("container-type", "BARREL").trim().toUpperCase(Locale.ROOT);
        if ("CHEST".equals(rawType)) {
            this.containerType = Material.CHEST;
        } else {
            this.containerType = Material.BARREL;
        }

        this.protectionSeconds = Math.max(0L, config.getLong("protection-seconds", 300L));
        this.expireSeconds = Math.max(0L, config.getLong("expire-seconds", 1800L));
        this.dropItemsOnExpire = config.getBoolean("drop-items-on-expire", true);
        this.searchRadius = Math.max(1, Math.min(16, config.getInt("search-radius", 5)));

        Set<String> worlds = new HashSet<>();
        for (String worldName : config.getStringList("disabled-worlds")) {
            if (worldName != null && !worldName.isBlank()) {
                worlds.add(worldName.trim().toLowerCase(Locale.ROOT));
            }
        }
        this.disabledWorlds = worlds;
    }

    public boolean isWorldDisabled(World world) {
        return world == null || disabledWorlds.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    public Material getContainerType() {
        return containerType;
    }

    public DeathChestData getChest(Block block) {
        if (block == null) {
            return null;
        }
        String key = DeathChestData.locationKey(
                block.getWorld().getName(),
                block.getX(),
                block.getY(),
                block.getZ()
        );
        return chests.get(key);
    }

    public boolean isDeathChest(Block block) {
        return getChest(block) != null;
    }

    public DeathChestData registerChest(Block block, Player owner) {
        long now = System.currentTimeMillis();
        long protectionUntil = protectionSeconds > 0L ? now + (protectionSeconds * 1000L) : 0L;
        long expireAt = expireSeconds > 0L ? now + (expireSeconds * 1000L) : 0L;

        DeathChestData data = new DeathChestData(
                block.getWorld().getName(),
                block.getX(),
                block.getY(),
                block.getZ(),
                owner.getUniqueId(),
                owner.getName(),
                now,
                protectionUntil,
                expireAt
        );
        chests.put(data.key(), data);
        save();
        return data;
    }

    public boolean unregisterChest(Block block) {
        if (block == null) {
            return false;
        }
        String key = DeathChestData.locationKey(
                block.getWorld().getName(),
                block.getX(),
                block.getY(),
                block.getZ()
        );
        boolean removed = chests.remove(key) != null;
        if (removed) {
            save();
        }
        return removed;
    }

    public void placeContainerBlock(Block target) {
        target.setType(containerType, false);
        if (containerType == Material.CHEST && target.getBlockData() instanceof Chest chestData) {
            chestData.setType(Chest.Type.SINGLE);
            target.setBlockData(chestData, false);
        }
    }

    public void removeChestBlock(DeathChestData data, boolean dropItems) {
        chests.remove(data.key());

        World world = Bukkit.getWorld(data.worldName());
        if (world != null) {
            Block block = world.getBlockAt(data.x(), data.y(), data.z());
            if (block.getState() instanceof Container container) {
                Inventory inventory = container.getInventory();
                if (dropItems) {
                    Location dropLoc = block.getLocation().add(0.5, 0.5, 0.5);
                    for (ItemStack item : inventory.getContents()) {
                        if (item != null && !item.getType().isAir()) {
                            world.dropItemNaturally(dropLoc, item);
                        }
                    }
                }
                inventory.clear();
                block.setType(Material.AIR, true);
            }
        }
    }

    public void tickExpirations() {
        if (chests.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<DeathChestData> expired = new ArrayList<>();
        for (DeathChestData data : chests.values()) {
            if (data.isExpired(now)) {
                expired.add(data);
            }
        }
        if (expired.isEmpty()) {
            return;
        }
        for (DeathChestData data : expired) {
            removeChestBlock(data, dropItemsOnExpire);
        }
        save();
    }

    public Block findSafeLocation(Location deathLocation) {
        World world = deathLocation.getWorld();
        if (world == null) {
            return null;
        }

        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        int startX = deathLocation.getBlockX();
        int startY = deathLocation.getBlockY();
        int startZ = deathLocation.getBlockZ();

        // Handle void deaths by searching upward from the world minimum height.
        if (startY < minY) {
            int ceiling = Math.min(maxY, minY + 32);
            for (int y = minY; y <= ceiling; y++) {
                Block candidate = world.getBlockAt(startX, y, startZ);
                if (isSafeSpot(candidate)) {
                    return candidate;
                }
            }
            startY = minY;
        } else if (startY > maxY) {
            startY = maxY;
        }

        Block startBlock = world.getBlockAt(startX, startY, startZ);

        // Handle lava deaths by searching upward first to escape the lava pool.
        if (startBlock.getType() == Material.LAVA) {
            int ceiling = Math.min(maxY, startY + 16);
            for (int y = startY + 1; y <= ceiling; y++) {
                Block above = world.getBlockAt(startX, y, startZ);
                if (isSafeSpot(above)) {
                    return above;
                }
            }
        }

        if (isSafeSpot(startBlock)) {
            return startBlock;
        }

        Block best = null;
        double bestDistSq = Double.MAX_VALUE;

        for (int dy = -searchRadius; dy <= searchRadius; dy++) {
            int y = startY + dy;
            if (y < minY || y > maxY) {
                continue;
            }
            for (int dx = -searchRadius; dx <= searchRadius; dx++) {
                for (int dz = -searchRadius; dz <= searchRadius; dz++) {
                    Block candidate = world.getBlockAt(startX + dx, y, startZ + dz);
                    if (!isSafeSpot(candidate)) {
                        continue;
                    }
                    double distSq = (dx * dx) + (dy * dy) + (dz * dz);
                    if (distSq < bestDistSq) {
                        bestDistSq = distSq;
                        best = candidate;
                    }
                }
            }
        }

        return best;
    }

    public Block findAdjacentSafeLocation(Block primary) {
        World world = primary.getWorld();
        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;

        for (BlockFace face : ADJACENT_FACES) {
            Block relative = primary.getRelative(face);
            int y = relative.getY();
            if (y < minY || y > maxY) {
                continue;
            }
            if (isSafeSpot(relative)) {
                return relative;
            }
        }
        return null;
    }

    public boolean isSafeSpot(Block block) {
        if (block == null) {
            return false;
        }
        World world = block.getWorld();
        int y = block.getY();
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return false;
        }
        if (isDeathChest(block)) {
            return false;
        }
        Material type = block.getType();
        if (type == Material.LAVA || type == Material.FIRE || type == Material.SOUL_FIRE) {
            return false;
        }
        return type.isAir() || block.isReplaceable();
    }

    public void load() {
        chests.clear();
        if (!storageFile.exists()) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(storageFile);
        ConfigurationSection section = yaml.getConfigurationSection("chests");
        if (section == null) {
            return;
        }

        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            if (entry == null) {
                continue;
            }
            String worldName = entry.getString("world");
            String ownerUuidRaw = entry.getString("owner-uuid");
            String ownerName = entry.getString("owner-name", "Unknown");
            if (worldName == null || ownerUuidRaw == null) {
                continue;
            }
            UUID ownerUuid;
            try {
                ownerUuid = UUID.fromString(ownerUuidRaw);
            } catch (IllegalArgumentException ex) {
                continue;
            }

            int x = entry.getInt("x");
            int y = entry.getInt("y");
            int z = entry.getInt("z");
            long createdAt = entry.getLong("created-at", 0L);
            long protectionUntil = entry.getLong("protection-until", 0L);
            long expireAt = entry.getLong("expire-at", 0L);

            DeathChestData data = new DeathChestData(
                    worldName, x, y, z, ownerUuid, ownerName, createdAt, protectionUntil, expireAt
            );
            chests.put(data.key(), data);
        }
    }

    public void save() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create plugin data directory.");
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        int index = 0;
        for (DeathChestData data : chests.values()) {
            String path = "chests.c" + index++;
            yaml.set(path + ".world", data.worldName());
            yaml.set(path + ".x", data.x());
            yaml.set(path + ".y", data.y());
            yaml.set(path + ".z", data.z());
            yaml.set(path + ".owner-uuid", data.ownerUuid().toString());
            yaml.set(path + ".owner-name", data.ownerName());
            yaml.set(path + ".created-at", data.createdAt());
            yaml.set(path + ".protection-until", data.protectionUntil());
            yaml.set(path + ".expire-at", data.expireAt());
        }

        try {
            yaml.save(storageFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Failed to save chests.yml: " + ex.getMessage());
        }
    }
}
