package ru.magmaworld.catevent;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class LootManager {

    public static class LootEntry {
        public ItemStack item;
        public int chance;

        public LootEntry(ItemStack item, int chance) {
            this.item = item;
            this.chance = Math.max(5, Math.min(100, chance));
        }
    }

    private final Map<CatType, List<LootEntry>> lootTable = new EnumMap<>(CatType.class);
    private final File file;
    private final YamlConfiguration yaml;

    public LootManager() {
        MagmCatEventPlugin plugin = MagmCatEventPlugin.getInstance();
        this.file = new File(plugin.getDataFolder(), "loot.yml");
        this.yaml = YamlConfiguration.loadConfiguration(file);
        for (CatType type : CatType.values()) {
            lootTable.put(type, new ArrayList<>());
        }
        load();
    }

    public void load() {
        for (CatType type : CatType.values()) {
            List<LootEntry> list = lootTable.get(type);
            list.clear();
            String path = type.name();
            ConfigurationSection section = yaml.getConfigurationSection(path);
            if (section == null) continue;
            for (String key : section.getKeys(false)) {
                ItemStack item = yaml.getItemStack(path + "." + key + ".item");
                int chance = yaml.getInt(path + "." + key + ".chance", 50);
                if (item != null) {
                    list.add(new LootEntry(item, chance));
                }
            }
        }
    }

    public void save() {
        for (CatType type : CatType.values()) {
            String path = type.name();
            yaml.set(path, null);
            List<LootEntry> list = lootTable.get(type);
            for (int i = 0; i < list.size(); i++) {
                LootEntry entry = list.get(i);
                yaml.set(path + "." + i + ".item", entry.item);
                yaml.set(path + "." + i + ".chance", entry.chance);
            }
        }
        try {
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            yaml.save(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public List<LootEntry> getLoot(CatType type) {
        return lootTable.get(type);
    }

    public void dropLoot(CatType type, Location location) {
        if (location == null || location.getWorld() == null) return;
        List<LootEntry> entries = lootTable.get(type);
        if (entries == null || entries.isEmpty()) return;

        int targetCount = getTargetCount(type);
        List<LootEntry> shuffled = new ArrayList<>(entries);
        Collections.shuffle(shuffled, ThreadLocalRandom.current());

        int dropped = 0;
        for (LootEntry entry : shuffled) {
            if (dropped >= targetCount) break;
            if (entry.item == null) continue;
            if (ThreadLocalRandom.current().nextInt(100) < entry.chance) {
                location.getWorld().dropItemNaturally(location, entry.item.clone());
                dropped++;
            }
        }
    }

    private int getTargetCount(CatType type) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return switch (type) {
            case COMMON -> rng.nextInt(2, 6); // 2..5
            case RARE -> rng.nextInt(3, 6);   // 3..5
            case BOSS -> 20;                  // до 20 разных записей
            default -> 1;
        };
    }
}
