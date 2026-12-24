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

    private static final int REGION_HALF = 25; // 50x50 по X и Z вокруг центра
    private static final int ROLLBACK_DOWN = 8;
    private static final int ROLLBACK_UP = 16;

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
        Random rnd = new Random();
        for (int attempt = 0; attempt < 40; attempt++) {
            int absX = 200 + rnd.nextInt(1301);
            int absZ = 200 + rnd.nextInt(1301);
            int x = rnd.nextBoolean() ? absX : -absX;
            int z = rnd.nextBoolean() ? absZ : -absZ;
            int y = world.getHighestBlockYAt(x, z) + 1;
            Material ground = world.getBlockAt(x, y - 1, z).getType();
            if (ground != Material.WATER && ground != Material.LAVA && y > 0 && y < world.getMaxHeight() - sizeY - 2) {
                return new Location(world, x, y, z);
            }
        }
        int absX = 200 + rnd.nextInt(1301);
        int absZ = 200 + rnd.nextInt(1301);
        int x = rnd.nextBoolean() ? absX : -absX;
        int z = rnd.nextBoolean() ? absZ : -absZ;
        return new Location(world, x, world.getHighestBlockYAt(x, z) + 1, z);
    }

    public Location getRegionCenter() {
        if (activeOrigin == null) return null;
        return new Location(
                activeOrigin.getWorld(),
                activeOrigin.getBlockX() + sizeX / 2.0,
                activeOrigin.getBlockY() + 1.0,
                activeOrigin.getBlockZ() + sizeZ / 2.0
        );
    }

    public boolean spawnArena(Location origin) {
        if (!hasSavedArena() || origin.getWorld() == null) return false;
        cleanup();
        activeOrigin = origin.getBlock().getLocation();
        originalBlocks.clear();

        World w = activeOrigin.getWorld();
        Location center = getRegionCenter();
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();

        int minY = Math.max(w.getMinHeight(), cy - ROLLBACK_DOWN);
        int maxY = Math.min(w.getMaxHeight() - 1, cy + ROLLBACK_UP);

        for (int x = cx - REGION_HALF; x < cx + REGION_HALF; x++) {
            for (int z = cz - REGION_HALF; z < cz + REGION_HALF; z++) {
                for (int y = minY; y <= maxY; y++) {
                    Location loc = new Location(w, x, y, z);
                    originalBlocks.put(loc, w.getBlockAt(x, y, z).getBlockData().clone());
                }
            }
        }

        int ox = activeOrigin.getBlockX();
        int oy = activeOrigin.getBlockY();
        int oz = activeOrigin.getBlockZ();
        for (BlockEntry entry : savedArena) {
            w.getBlockAt(ox + entry.dx, oy + entry.dy, oz + entry.dz).setBlockData(entry.data.clone(), false);
        }
        return true;
    }

    public void cleanup() {
        if (activeOrigin == null || activeOrigin.getWorld() == null) return;
        World w = activeOrigin.getWorld();

        for (Map.Entry<Location, BlockData> entry : originalBlocks.entrySet()) {
            Block b = entry.getKey().getBlock();
            if (!b.getBlockData().equals(entry.getValue())) {
                b.setBlockData(entry.getValue().clone(), false);
            }
        }

        for (Player p : w.getPlayers()) {
            if (isInsideArena(p.getLocation())) {
                Block feet = p.getLocation().getBlock();
                Block head = feet.getRelative(0, 1, 0);
                if (!feet.isPassable() || !head.isPassable()) {
                    int topY = w.getHighestBlockYAt(feet.getX(), feet.getZ()) + 1;
                    p.teleport(new Location(w, p.getLocation().getX(), topY, p.getLocation().getZ()));
                }
            }
        }

        originalBlocks.clear();
        activeOrigin = null;
    }

    public boolean isInsideArena(Location loc) {
        Location center = getRegionCenter();
        if (center == null || loc.getWorld() != center.getWorld()) return false;
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();

        return x >= cx - REGION_HALF && x < cx + REGION_HALF
                && z >= cz - REGION_HALF && z < cz + REGION_HALF
                && y >= cy - ROLLBACK_DOWN && y <= cy + ROLLBACK_UP;
    }

    public Location getCenter() {
        return getRegionCenter();
    }

    public Location getActiveOrigin() {
        return activeOrigin;
    }

    private String fmt(Location l) {
        return l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ();
    }
}
