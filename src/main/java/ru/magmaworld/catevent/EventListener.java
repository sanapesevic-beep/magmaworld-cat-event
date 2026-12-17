package ru.magmaworld.catevent;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Iterator;

public class EventListener implements Listener {

    private final ArenaManager arenaManager;
    private final EventManager eventManager;

    public EventListener(ArenaManager arenaManager, EventManager eventManager) {
        this.arenaManager = arenaManager;
        this.eventManager = eventManager;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent e) {
        if (eventManager.getState() == EventManager.State.WAITING) {
            if (e.getFrom().getBlockX() != e.getTo().getBlockX()
                    || e.getFrom().getBlockY() != e.getTo().getBlockY()
                    || e.getFrom().getBlockZ() != e.getTo().getBlockZ()) {
                eventManager.onPlayerMove(e.getPlayer());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        if (eventManager.getState() != EventManager.State.IDLE && arenaManager.isInsideArena(e.getBlock().getLocation())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cВо время ивента ломать блоки нельзя.");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent e) {
        if (eventManager.getState() != EventManager.State.IDLE && arenaManager.isInsideArena(e.getBlock().getLocation())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cВо время ивента ставить блоки нельзя.");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (eventManager.getState() == EventManager.State.IDLE) return;
        Iterator<Block> it = e.blockList().iterator();
        while (it.hasNext()) {
            if (arenaManager.isInsideArena(it.next().getLocation())) {
                it.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (eventManager.getState() == EventManager.State.IDLE) return;
        Iterator<Block> it = e.blockList().iterator();
        while (it.hasNext()) {
            if (arenaManager.isInsideArena(it.next().getLocation())) {
                it.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPvpDamage(EntityDamageByEntityEvent e) {
        if (eventManager.getState() == EventManager.State.IDLE) return;
        if (e.getEntity() instanceof Player && e.getDamager() instanceof Player) {
            if (arenaManager.isInsideArena(e.getEntity().getLocation())) {
                e.setCancelled(false);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEventEntityDamage(EntityDamageEvent e) {
        if (eventManager.getState() == EventManager.State.IDLE) return;
        if (eventManager.isBoss(e.getEntity().getUniqueId())) {
            eventManager.onBossDamaged(e.getEntity().getUniqueId());
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent e) {
        if (eventManager.getState() == EventManager.State.IDLE) return;
        if (eventManager.onEntityDeath(e.getEntity().getUniqueId(), e.getEntity().getLocation())) {
            e.getDrops().clear();
            e.setDroppedExp(0);
        }
    }
}
