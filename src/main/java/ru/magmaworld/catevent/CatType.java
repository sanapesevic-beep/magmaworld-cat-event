package ru.magmaworld.catevent;

import org.bukkit.entity.Cat;

public enum CatType {
    COMMON("Обычная", Cat.Type.TABBY, 1.0, 20.0),
    RARE("Редкая", Cat.Type.BLACK, 1.2, 30.0),
    BOSS("Кошка-Босс", Cat.Type.WHITE, 2.5, 500.0);

    private final String title;
    private final Cat.Type bukkitType;
    private final double scale;
    private final double maxHealth;

    CatType(String title, Cat.Type bukkitType, double scale, double maxHealth) {
        this.title = title;
        this.bukkitType = bukkitType;
        this.scale = scale;
        this.maxHealth = maxHealth;
    }

    public String getTitle() {
        return title;
    }

    public Cat.Type getBukkitType() {
        return bukkitType;
    }

    public double getScale() {
        return scale;
    }

    public double getMaxHealth() {
        return maxHealth;
    }
}
