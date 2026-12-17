package ru.magmaworld.catevent;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.*;

public class LootGui implements Listener {

    private final LootManager lootManager;
    private final Map<UUID, CatType> openMenus = new HashMap<>();

    public LootGui(LootManager lootManager) {
        this.lootManager = lootManager;
    }

    public void open(Player player, CatType type) {
        Inventory inv = Bukkit.createInventory(null, 54, "Лут: " + type.getTitle());
        List<LootManager.LootEntry> entries = lootManager.getLoot(type);
        for (int i = 0; i < Math.min(45, entries.size()); i++) {
            LootManager.LootEntry entry = entries.get(i);
            inv.setItem(i, decorate(entry.item.clone(), entry.chance));
        }
        ItemStack save = new ItemStack(Material.LIME_DYE);
        ItemMeta meta = save.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§aСохранить лут");
            save.setItemMeta(meta);
        }
        inv.setItem(49, save);
        openMenus.put(player.getUniqueId(), type);
        player.openInventory(inv);
    }
      private ItemStack decorate(ItemStack base, int chance) {
        ItemStack item = base.clone();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.removeIf(line -> line.startsWith("§7Шанс:") || line.startsWith("§8ЛКМ:"));
            lore.add("§7Шанс: §e" + chance + "%");
            lore.add("§8ЛКМ: +5% | ПКМ: -5% | Shift+ПКМ: убрать");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack cleanItem(ItemStack decorated) {
        ItemStack item = decorated.clone();
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasLore()) {
            List<String> lore = new ArrayList<>(meta.getLore());
            lore.removeIf(line -> line.startsWith("§7Шанс:") || line.startsWith("§8ЛКМ:"));
            meta.setLore(lore.isEmpty() ? null : lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private int readChance(ItemStack item) {
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasLore()) return 50;
        for (String line : item.getItemMeta().getLore()) {
            if (line.startsWith("§7Шанс: §e")) {
                try {
                    return Integer.parseInt(line.replace("§7Шанс: §e", "").replace("%", "").trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return 50;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        CatType type = openMenus.get(player.getUniqueId());
        if (type == null || e.getView().getTopInventory() != e.getInventory()) return;

        int slot = e.getRawSlot();
        if (slot == 49) {
            e.setCancelled(true);
            saveFromInventory(player, e.getInventory(), type);
            player.closeInventory();
            player.sendMessage("§aЛут для «" + type.getTitle() + "» сохранён.");
            return;
        }
        if (slot >= 45 && slot < 54) {
            e.setCancelled(true);
            return;
        }
        if (slot >= 0 && slot < 45) {
            ItemStack current = e.getInventory().getItem(slot);
            if (current != null && current.getType() != Material.AIR) {
                if (e.getClick() == ClickType.SHIFT_RIGHT) {
                    e.setCancelled(true);
                    e.getInventory().setItem(slot, null);
                } else if (e.getClick() == ClickType.LEFT || e.getClick() == ClickType.RIGHT) {
                    e.setCancelled(true);
                    int delta = (e.getClick() == ClickType.LEFT) ? 5 : -5;
                    int next = Math.max(5, Math.min(100, readChance(current) + delta));
                    e.getInventory().setItem(slot, decorate(cleanItem(current), next));
                }
            }
        }
    }

    private void saveFromInventory(Player player, Inventory inv, CatType type) {
        List<LootManager.LootEntry> list = lootManager.getLoot(type);
        list.clear();
        for (int i = 0; i < 45; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack != null && stack.getType() != Material.AIR) {
                list.add(new LootManager.LootEntry(cleanItem(stack), readChance(stack)));
            }
        }
        lootManager.save();
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        openMenus.remove(e.getPlayer().getUniqueId());
    }
}
