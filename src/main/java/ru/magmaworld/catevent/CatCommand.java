package ru.magmaworld.catevent;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class CatCommand implements CommandExecutor, TabCompleter {

    private final ArenaManager arenaManager;
    private final EventManager eventManager;
    private final LootGui lootGui;

    public CatCommand(ArenaManager arenaManager, EventManager eventManager, LootGui lootGui) {
        this.arenaManager = arenaManager;
        this.eventManager = eventManager;
        this.lootGui = lootGui;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("magmcatevent.admin")) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start" -> {
                if (sender instanceof Player player) {
                    eventManager.startEvent(player);
                } else {
                    eventManager.startEvent(null);
                }
            }
            case "stop" -> {
                eventManager.stopEvent();
                sender.sendMessage("§eИвент с кошками остановлен, зона откатана.");
            }
            case "pos1" -> {
                Player player = requirePlayer(sender);
                if (player != null) arenaManager.setPos1(player, player.getLocation());
            }
            case "pos2" -> {
                Player player = requirePlayer(sender);
                if (player != null) arenaManager.setPos2(player, player.getLocation());
            }
            case "setsave" -> {
                Player player = requirePlayer(sender);
                if (player != null) arenaManager.saveArena(player);
            }
            case "loot" -> {
                Player player = requirePlayer(sender);
                if (player != null) {
                    CatType type = parseCatType(args.length > 1 ? args[1] : "common");
                    lootGui.open(player, type);
                }
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) return player;
        sender.sendMessage("Команду может выполнить только игрок.");
        return null;
    }

    private CatType parseCatType(String input) {
        return switch (input.toLowerCase()) {
            case "rare", "редкая" -> CatType.RARE;
            case "boss", "босс" -> CatType.BOSS;
            default -> CatType.COMMON;
        };
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6[MagmaWorld] §eКоманды ивента с кошками:");
        sender.sendMessage("§f/cat pos1 §7- точка 1 постройки");
        sender.sendMessage("§f/cat pos2 §7- точка 2 постройки");
        sender.sendMessage("§f/cat setsave §7- сохранить постройку");
        sender.sendMessage("§f/cat start §7- запустить ивент");
        sender.sendMessage("§f/cat stop §7- остановить и откатить");
        sender.sendMessage("§f/cat loot [common|rare|boss] §7- настройка лута");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("magmcatevent.admin")) return Collections.emptyList();
        if (args.length == 1) {
            return filter(Arrays.asList("pos1", "pos2", "setsave", "start", "stop", "loot"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("loot")) {
            return filter(Arrays.asList("common", "rare", "boss"), args[1]);
        }
        return Collections.emptyList();
    }

    private List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase();
        return options.stream().filter(s -> s.startsWith(p)).collect(Collectors.toList());
    }
}
