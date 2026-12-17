package ru.magmaworld.catevent;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.File;
import java.io.IOException;
import java.util.*;

public class ArenaManager {

    private final Map<UUID, Location> pos1 = new HashMap<>();
    private final Map<UUID, Location> pos2 = new HashMap<>();
    private final List<BlockEntry> savedArena = new ArrayList<>();
    private final Map<Location, BlockData> originalBlocks = new LinkedHashMap<>();

    private Location activeOrigin;
    private int sizeX, sizeY, sizeZ;
    private final File file;
    private final YamlConfiguration yaml;

    public static class BlockEntry {
        public final int dx, dy, dz;
        public final BlockData data;

        public BlockEntry(int dx, int dy, int dz, BlockData data) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.data = data;
        }
    }

    public ArenaManager() {
        this.file = new File(MagmCatEventPlugin.getInstance().getDataFolder(), "arena.yml");
        this.yaml = YamlConfiguration.loadConfiguration(file);
        loadArena();
    }

    public void setPos1(Player p, Location loc) {
        pos1.put(p.getUniqueId(), loc.getBlock().getLocation());
        p.sendMessage("§aТочка 1 установлена: §f" + fmt(loc));
    }

    public void setPos2(Player p, Location loc) {
        pos2.put(p.getUniqueId(), loc.getBlock().getLocation());
        p.sendMessage("§aТочка 2 установлена: §f" + fmt(loc));
    }

    public boolean saveArena(Player p) {
        Location a = pos1.get(p.getUniqueId());
        Location b = pos2.get(p.getUniqueId());
        if (a == null || b == null || a.getWorld() != b.getWorld()) {
            p.sendMessage("§cСначала задай обе точки (/cat pos1 и /cat pos2) в одном мире.");
            return false;
        }
        int minX = Math.min(a.getBlockX(), b.getBlockX());
        int minY = Math.min(a.getBlockY(), b.getBlockY());
        int minZ = Math.min(a.getBlockZ(), b.getBlockZ());
        int maxX = Math.max(a.getBlockX(), b.getBlockX());
        int maxY = Math.max(a.getBlockY(), b.getBlockY());
        int maxZ = Math.max(a.getBlockZ(), b.getBlockZ());

        savedArena.clear();
        List<String> raw = new ArrayList<>();
        World w = a.getWorld();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockData data = w.getBlockAt(x, y, z).getBlockData().clone();
                    int dx = x - minX, dy = y - minY, dz = z - minZ;
                    savedArena.add(new BlockEntry(dx, dy, dz, data));
                    raw.add(dx + ";" + dy + ";" + dz + ";" + data.getAsString());
                }
            }
        }
        sizeX = maxX - minX + 1;
        sizeY = maxY - minY + 1;
        sizeZ = maxZ - minZ + 1;

        yaml.set("sizeX", sizeX);
        yaml.set("sizeY", sizeY);
        yaml.set("sizeZ", sizeZ);
        yaml.set("blocks", raw);
        try {
            if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
            yaml.save(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
        p.sendMessage("§aПостройка сохранена (" + sizeX + "x" + sizeY + "x" + sizeZ + ").");
        return true;
    }
      public void loadArena() {
        savedArena.clear();
        sizeX = yaml.getInt("sizeX", 0);
        sizeY = yaml.getInt("sizeY", 0);
        sizeZ = yaml.getInt("sizeZ", 0);
        List<String> raw = yaml.getStringList("blocks");
        for (String line : raw) {
            String[] parts = line.split(";", 4);
            if (parts.length < 4) continue;
            try {
                int dx = Integer.parseInt(parts[0]);
                int dy = Integer.parseInt(parts[1]);
                int dz = Integer.parseInt(parts[2]);
                BlockData data = Bukkit.createBlockData(parts[3]);
                savedArena.add(new BlockEntry(dx, dy, dz, data));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public boolean hasSavedArena() {
        return !savedArena.isEmpty() && sizeX > 0 && sizeY > 0 && sizeZ > 0;
    }

    public Location pickEventOrigin(World world) {
        for (int attempt = 0; attempt < 40; attempt++) {
            int x = randomCoord();
            int z = randomCoord();
            int y = world.getHighestBlockYAt(x, z) + 1;
            Material ground = world.getBlockAt(x, y - 1, z).getType();
            if (ground != Material.WATER && ground != Material.LAVA && y > 0 && y < world.getMaxHeight() - sizeY - 2) {
                return new Location(world, x, y, z);
            }
        }
        int x = randomCoord();
        int z = randomCoord();
        return new Location(world, x, world.getHighestBlockYAt(x, z) + 1, z);
    }

    private int randomCoord() {
        int abs = 200 + new Random().nextInt(1301);
        return new Random().nextBoolean() ? abs : -abs;
    }

    public boolean spawnArena(Location origin) {
        if (!hasSavedArena() || origin.getWorld() == null) return false;
        cleanup();
        activeOrigin = origin.getBlock().getLocation();
        originalBlocks.clear();
        World w = activeOrigin.getWorld();
        int ox = activeOrigin.getBlockX();
        int oy = activeOrigin.getBlockY();
        int oz = activeOrigin.getBlockZ();

        for (int x = ox; x < ox + sizeX;
             
