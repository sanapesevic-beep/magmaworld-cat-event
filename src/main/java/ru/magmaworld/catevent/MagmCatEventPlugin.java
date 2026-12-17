package ru.magmaworld.catevent;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class MagmCatEventPlugin extends JavaPlugin {

    private static MagmCatEventPlugin instance;

    private ArenaManager arenaManager;
    private LootManager lootManager;
    private LootGui lootGui;
    private EventManager eventManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        this.arenaManager = new ArenaManager();
        this.lootManager = new LootManager();
        this.lootGui = new LootGui(lootManager);
        this.eventManager = new EventManager(arenaManager, lootManager);

        getServer().getPluginManager().registerEvents(lootGui, this);
        getServer().getPluginManager().registerEvents(new EventListener(arenaManager, eventManager), this);

        PluginCommand cmd = getCommand("cat");
        if (cmd != null) {
            CatCommand catCommand = new CatCommand(arenaManager, eventManager, lootGui);
            cmd.setExecutor(catCommand);
            cmd.setTabCompleter(catCommand);
        }

        getLogger().info("MagmCatEvent включён для сервера MagmaWorld.");
    }

    @Override
    public void onDisable() {
        if (eventManager != null) {
            eventManager.stopEvent();
        }
        getLogger().info("MagmCatEvent выключен; активный ивент очищен.");
    }

    public static MagmCatEventPlugin getInstance() {
        return instance;
    }
}
