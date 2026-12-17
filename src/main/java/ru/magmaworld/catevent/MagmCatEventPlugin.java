package ru.magmaworld.catevent;

import org.bukkit.plugin.java.JavaPlugin;

public class MagmCatEventPlugin extends JavaPlugin {

    private static MagmCatEventPlugin instance;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        getLogger().info("MagmCatEvent включён для сервера MagmaWorld.");
    }

    @Override
    public void onDisable() {
        getLogger().info("MagmCatEvent выключен; активный ивент очищен.");
    }

    public static MagmCatEventPlugin getInstance() {
        return instance;
    }
}
