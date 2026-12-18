package ru.magmaworld.catevent;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class EventManager {

    public enum State { IDLE, WAITING, STAGE_1, STAGE_2, BOSS, LOOT_COLLECT }

    private final ArenaManager arenaManager;
    private final LootManager lootManager;
    private final BossBar bossBar;
    private final Set<UUID> spawnedCats = new HashSet<>();

    private State state = State.IDLE;
    private UUID bossId;
    private BukkitTask mainTask;
    private int secondsLeft;
    private int spawnCounter;

    public EventManager(ArenaManager arenaManager, LootManager lootManager) {
        this.arenaManager = arenaManager;
        this.lootManager = lootManager;
        this.bossBar = Bukkit.createBossBar("§eИвент с кошками", BarColor.YELLOW, BarStyle.SOLID);
    }

    public State getState() {
        return state;
    }

    public boolean isBoss(UUID entityId) {
        return entityId != null && entityId.equals(bossId);
    }

    public boolean isEventEntity(UUID entityId) {
        return entityId != null && (spawnedCats.contains(entityId) || entityId.equals(bossId));
    }

    private void sendNotice(Player admin, String message) {
        if (admin != null) {
            admin.sendMessage(message);
        } else {
            Bukkit.getLogger().info(ChatColor.stripColor(message));
        }
    }

    public boolean startEvent(Player admin) {
        if (!arenaManager.hasSavedArena()) {
            sendNotice(admin, "§cСначала сохрани постройку через /cat pos1, /cat pos2 и /cat setsave.");
            return false;
        }
        World world = Bukkit.getWorlds().get(0);
        Location origin = arenaManager.pickEventOrigin(world);
        if (!arenaManager.spawnArena(origin)) {
            sendNotice(admin, "§cНе удалось поставить арену.");
            return false;
        }
        stopTasks();
        spawnedCats.clear();
        bossId = null;
        state = State.WAITING;
        secondsLeft = 15 * 60;
        spawnCounter = 0;

        String coords = origin.getBlockX() + ", " + origin.getBlockY() + ", " + origin.getBlockZ();
        System.setProperty("magmaevents.last_coords", coords);

        bossBar.setColor(BarColor.YELLOW);
        bossBar.setTitle("§eИвент с кошками | Ожидание игрока: 15:00");
        bossBar.setProgress(1.0);
        Bukkit.broadcastMessage("§6[MagmaWorld] §eИвент с кошками открыт! Координаты: §f"
                + coords + " §e(15 мин до закрытия).");
        startLoop();
        return true;
    }

    public void onPlayerMove(Player player) {
        if (state == State.WAITING && player.getGameMode() == GameMode.SURVIVAL
                && arenaManager.isInsideArena(player.getLocation())) {
            state = State.STAGE_1;
            secondsLeft = 2 * 60;
            spawnCounter = 0;
            bossBar.setColor(BarColor.GREEN);
            Bukkit.broadcastMessage("§6[MagmaWorld] §aИвент с кошками активирован! Начался Этап 1.");
        }
    }

    private void startLoop() {
        mainTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (state == State.IDLE) {
                    cancel();
                    return;
                }
                updateBossBarPlayers();
                secondsLeft--;

                switch (state) {
                    case WAITING -> {
                        updateBar("§eИвент с кошками | Ожидание игрока: " + fmtTime(secondsLeft), 1.0);
                        if (secondsLeft <= 0) {
                            Bukkit.broadcastMessage("§6[MagmaWorld] §7Никто не пришёл за 15 минут — ивент закрыт.");
                            stopEvent();
                        }
                    }
                    case STAGE_1 -> {
                        spawnCounter++;
                        if (spawnCounter % 10 == 0) {
                            spawnRegularCat(false);
                        }
                        updateBar("§aЭтап 1 (Обычные кошки) | " + fmtTime(secondsLeft), Math.max(0.0, secondsLeft / 120.0));
                        if (secondsLeft <= 0) {
                            state = State.STAGE_2;
                            secondsLeft = 60;
                            spawnCounter = 0;
                            bossBar.setColor(BarColor.RED);
                            Bukkit.broadcastMessage("§6[MagmaWorld] §cЭтап 2! Кошки спавнятся в 2 раза быстрее!");
                        }
                    }
                    case STAGE_2 -> {
                        spawnCounter++;
                        if (spawnCounter % 5 == 0) {
                            spawnRegularCat(true);
                        }
                        updateBar("§cЭтап 2 (Усиленный спавн) | " + fmtTime(secondsLeft), Math.max(0.0, secondsLeft / 60.0));
                        if (secondsLeft <= 0) {
                            state = State.BOSS;
                            secondsLeft = 600;
                            bossBar.setColor(BarColor.PURPLE);
                            spawnBossCat();
                            updateBossHealthDisplay();
                            Bukkit.broadcastMessage("§6[MagmaWorld] §5Этап 3! Появилась Кошка-Босс (500 HP)!");
                        }
                    }
                    case BOSS -> {
                        updateBossHealthDisplay();
                        if (secondsLeft <= 0) {
                            Bukkit.broadcastMessage("§6[MagmaWorld] §7Время босса вышло — ивент завершён.");
                            stopEvent();
                        }
                    }
                    case LOOT_COLLECT -> {
                        updateBar("§6Босс повержен! Сбор лута: " + fmtTime(secondsLeft), Math.max(0.0, secondsLeft / 120.0));
                        if (secondsLeft <= 0) {
                            Bukkit.broadcastMessage("§6[MagmaWorld] §eВремя на сбор лута вышло, зона откатывается.");
                            stopEvent();
                        }
                    }
                    default -> cancel();
                }
            }
        }.runTaskTimer(MagmCatEventPlugin.getInstance(), 20L, 20L);
    }

    public void onBossDamaged(UUID entityId) {
        if (isBoss(entityId) && state == State.BOSS) {
            Bukkit.getScheduler().runTask(MagmCatEventPlugin.getInstance(), this::updateBossHealthDisplay);
        }
    }

    private void updateBossHealthDisplay() {
        if (bossId == null) {
            updateBar("§5Этап 3: Кошка-Босс | Осталось: " + fmtTime(secondsLeft), 0.0);
            return;
        }
        Entity ent = Bukkit.getEntity(bossId);
        if (!(ent instanceof Cat boss) || boss.isDead()) {
            return;
        }
        double maxHp = CatType.BOSS.getMaxHealth();
        AttributeInstance attr = boss.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null && attr.getBaseValue() > 0) {
            maxHp = attr.getBaseValue();
        }
        double hp = Math.max(0.0, boss.getHealth());
        double ratio = Math.max(0.0, Math.min(1.0, hp / maxHp));
        int hpRounded = (int) Math.ceil(hp);
        int maxRounded = (int) Math.round(maxHp);

        boss.setCustomName("§5§lКОШКА-БОСС §d(" + hpRounded + "/" + maxRounded + " HP)");
        updateBar("§5Босс: " + hpRounded + "/" + maxRounded + " HP | " + fmtTime(secondsLeft), ratio);
    }

    private void spawnRegularCat(boolean rareChance) {
        Location center = arenaManager.getCenter();
        if (center == null || center.getWorld() == null) return;
        double ox = ThreadLocalRandom.current().nextDouble(-7.0, 7.0);
        double oz = ThreadLocalRandom.current().nextDouble(-7.0, 7.0);
        Location loc = center.clone().add(ox, 0.5, oz);
        CatType type = (rareChance && ThreadLocalRandom.current().nextInt(100) < 35) ? CatType.RARE : CatType.COMMON;
        Cat cat = center.getWorld().spawn(loc, Cat.class, c -> {
            c.setCatType(type.getBukkitType());
            c.setCustomName("§f" + type.getTitle());
            c.setCustomNameVisible(true);
            AttributeInstance maxHp = c.getAttribute(Attribute.MAX_HEALTH);
            if (maxHp != null) {
                maxHp.setBaseValue(type.getMaxHealth());
                c.setHealth(type.getMaxHealth());
            }
            AttributeInstance scale = c.getAttribute(Attribute.SCALE);
            if (scale != null) {
                scale.setBaseValue(type.getScale());
            }
        });
        spawnedCats.add(cat.getUniqueId());
    }

    private void spawnBossCat() {
        Location center = arenaManager.getCenter();
        if (center == null || center.getWorld() == null) return;
        Cat boss = center.getWorld().spawn(center.clone().add(0, 0.5, 0), Cat.class, c -> {
            c.setCatType(CatType.BOSS.getBukkitType());
            c.setCustomName("§5§lКОШКА-БОСС §d(500/500 HP)");
            c.setCustomNameVisible(true);
            AttributeInstance maxHp = c.getAttribute(Attribute.MAX_HEALTH);
            if (maxHp != null) {
                maxHp.setBaseValue(CatType.BOSS.getMaxHealth());
                c.setHealth(CatType.BOSS.getMaxHealth());
            }
            AttributeInstance scale = c.getAttribute(Attribute.SCALE);
            if (scale != null) {
                scale.setBaseValue(CatType.BOSS.getScale());
            }
        });
        bossId = boss.getUniqueId();
        spawnedCats.add(bossId);
    }

    public boolean onEntityDeath(UUID entityId, Location deathLoc) {
        if (!spawnedCats.remove(entityId)) return false;
        if (entityId.equals(bossId)) {
            bossId = null;
            lootManager.dropLoot(CatType.BOSS, deathLoc);
            if (state == State.BOSS) {
                state = State.LOOT_COLLECT;
                secondsLeft = 2 * 60;
                bossBar.setColor(BarColor.BLUE);
                Bukkit.broadcastMessage("§6[MagmaWorld] §aКошка-Босс повержена! У вас есть 2 минуты на сбор лута.");
            }
        } else {
            CatType type = ThreadLocalRandom.current().nextInt(100) < 35 ? CatType.RARE : CatType.COMMON;
            lootManager.dropLoot(type, deathLoc);
        }
        return true;
    }

    private void updateBossBarPlayers() {
        Location center = arenaManager.getCenter();
        if (center == null || center.getWorld() == null) {
            bossBar.removeAll();
            return;
        }
        Set<Player> nearby = new HashSet<>();
        for (Player p : center.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(center) <= 45 * 45) {
                nearby.add(p);
                bossBar.addPlayer(p);
            }
        }
        bossBar.getPlayers().stream().filter(p -> !nearby.contains(p)).forEach(bossBar::removePlayer);
    }

    private void updateBar(String title, double progress) {
        bossBar.setTitle(title);
        bossBar.setProgress(Math.max(0.0, Math.min(1.0, progress)));
    }

    private String fmtTime(int totalSec) {
        int m = Math.max(0, totalSec) / 60;
        int s = Math.max(0, totalSec) % 60;
        return String.format("%02d:%02d", m, s);
    }

    private void stopTasks() {
        if (mainTask != null) {
            mainTask.cancel();
            mainTask = null;
        }
    }

    public void stopEvent() {
        stopTasks();
        state = State.IDLE;
        bossId = null;
        bossBar.removeAll();
        for (UUID id : spawnedCats) {
            Entity ent = Bukkit.getEntity(id);
            if (ent != null) ent.remove();
        }
        spawnedCats.clear();
        arenaManager.cleanup();
    }
                                  }
    
