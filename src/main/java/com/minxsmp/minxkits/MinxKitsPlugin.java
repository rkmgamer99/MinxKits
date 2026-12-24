package com.minxsmp.minxkits;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class MinxKitsPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {

    private KitManager kitManager;
    private KitGUI kitGUI;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.kitManager = new KitManager(this);
        this.kitGUI = new KitGUI(this, kitManager);

        getServer().getPluginManager().registerEvents(kitGUI, this);

        if (getCommand("kit") != null) {
            getCommand("kit").setExecutor(this);
            getCommand("kit").setTabCompleter(this);
        }

        getLogger().info("MinxKits v1.0.0 enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (kitManager != null) {
            kitManager.saveCooldowns();
        }
        getLogger().info("MinxKits disabled.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(kitManager.getMessage("player-only", null));
                return true;
            }
            kitGUI.openMainMenu(player);
            return true;
        }

        String sub = args[0].toLowerCase();

        if (sub.equals("reload")) {
            if (!sender.hasPermission("minxkits.admin")) {
                sender.sendMessage(kitManager.getMessage("no-permission", Map.of("kit", "admin")));
                return true;
            }
            reloadConfig();
            sender.sendMessage(kitManager.getMessage("reloaded", null));
            return true;
        }

        if (sub.equals("setitems")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(kitManager.getMessage("player-only", null));
                return true;
            }
            if (!player.hasPermission("minxkits.admin")) {
                player.sendMessage(kitManager.getMessage("no-permission", Map.of("kit", "admin")));
                return true;
            }
            if (args.length < 2) {
                player.sendMessage(kitManager.getMessage("usage", null));
                return true;
            }
            String kitName = args[1].toLowerCase();
            if (!kitManager.kitExists(kitName)) {
                player.sendMessage(kitManager.getMessage("kit-not-found", Map.of("kit", kitName)));
                return true;
            }
            kitManager.saveKitItems(kitName, player);
            player.sendMessage(kitManager.getMessage("kit-saved", Map.of("kit", kitName)));
            return true;
        }

        // If player runs /kit <kitName> directly
        if (sender instanceof Player player && kitManager.kitExists(sub)) {
            kitManager.claimKit(player, sub);
            return true;
        }

        sender.sendMessage(kitManager.getMessage("usage", null));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>(kitManager.getKitNames());
            if (sender.hasPermission("minxkits.admin")) {
                suggestions.addAll(Arrays.asList("setitems", "reload"));
            }
            return filterPrefix(suggestions, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("setitems") && sender.hasPermission("minxkits.admin")) {
            return filterPrefix(new ArrayList<>(kitManager.getKitNames()), args[1]);
        }
        return Collections.emptyList();
    }

    private List<String> filterPrefix(List<String> options, String prefix) {
        String lower = prefix.toLowerCase();
        List<String> result = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase().startsWith(lower)) {
                result.add(opt);
            }
        }
        return result;
    }
}
