package com.minxsmp.minxkits;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KitManager {

    private final MinxKitsPlugin plugin;
    private final File cooldownFile;
    private FileConfiguration cooldownConfig;
    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");

    public KitManager(MinxKitsPlugin plugin) {
        this.plugin = plugin;
        this.cooldownFile = new File(plugin.getDataFolder(), "cooldowns.yml");
        loadCooldowns();
    }

    private void loadCooldowns() {
        if (!cooldownFile.exists()) {
            try {
                plugin.getDataFolder().mkdirs();
                cooldownFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Could not create cooldowns.yml: " + e.getMessage());
            }
        }
        cooldownConfig = YamlConfiguration.loadConfiguration(cooldownFile);
    }

    public void saveCooldowns() {
        try {
            cooldownConfig.save(cooldownFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save cooldowns.yml: " + e.getMessage());
        }
    }

    public String color(String text) {
        if (text == null) return "";
        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuilder buffer = new StringBuilder();
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("§x");
            for (char c : hex.toCharArray()) {
                replacement.append('§').append(c);
            }
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(buffer);
        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }

    public String getPrefix() {
        return color(plugin.getConfig().getString("branding.prefix", "&#00E5FF&lMinxKits &8» &r"));
    }

    public String getMessage(String key, Map<String, String> placeholders) {
        String msg = plugin.getConfig().getString("messages." + key, "");
        msg = msg.replace("{prefix}", getPrefix());
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                msg = msg.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        return color(msg);
    }

    public Set<String> getKitNames() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("kits");
        return section == null ? Collections.emptySet() : section.getKeys(false);
    }

    public boolean kitExists(String kitName) {
        return plugin.getConfig().isConfigurationSection("kits." + kitName.toLowerCase());
    }

    public void saveKitItems(String kitName, Player player) {
        String key = kitName.toLowerCase();
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() != Material.AIR) {
                items.add(item.clone());
            }
        }
        plugin.getConfig().set("kits." + key + ".custom-items", items);
        plugin.saveConfig();
    }

    @SuppressWarnings("unchecked")
    public List<ItemStack> getKitItems(String kitName) {
        String key = kitName.toLowerCase();
        String path = "kits." + key;

        // First check if saved via /kit setitems <kit> (preserves custom names, lore, enchants)
        if (plugin.getConfig().contains(path + ".custom-items")) {
            List<?> raw = plugin.getConfig().getList(path + ".custom-items");
            if (raw != null && !raw.isEmpty()) {
                List<ItemStack> custom = new ArrayList<>();
                for (Object obj : raw) {
                    if (obj instanceof ItemStack item) {
                        custom.add(item.clone());
                    }
                }
                return custom;
            }
        }

        // Otherwise load default string-based items from config.yml
        List<ItemStack> result = new ArrayList<>();
        List<String> lines = plugin.getConfig().getStringList(path + ".items");
        for (String line : lines) {
            ItemStack item = parseItemString(line);
            if (item != null) result.add(item);
        }
        return result;
    }

    private ItemStack parseItemString(String line) {
        try {
            String[] parts = line.split(":", 3);
            Material mat = Material.matchMaterial(parts[0].trim().toUpperCase());
            if (mat == null) return null;

            int amount = parts.length >= 2 ? Integer.parseInt(parts[1].trim()) : 1;
            ItemStack item = new ItemStack(mat, amount);

            if (parts.length == 3 && !parts[2].isBlank()) {
                ItemMeta meta = item.getItemMeta();
                String[] enchants = parts[2].split(",");
                for (String encStr : enchants) {
                    String[] encParts = encStr.trim().split(":");
                    if (encParts.length == 2) {
                        String encName = encParts[0].trim().toLowerCase();
                        int level = Integer.parseInt(encParts[1].trim());
                        Enchantment ench = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(encName));
                        if (ench != null && meta != null) {
                            meta.addEnchant(ench, level, true); // true = allow OP levels (V, VII, etc.)
                        }
                    }
                }
                item.setItemMeta(meta);
            }
            return item;
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to parse kit item: " + line);
            return null;
        }
    }

    public long getRemainingCooldown(UUID uuid, String kitName) {
        String key = uuid.toString() + "." + kitName.toLowerCase();
        long expireAt = cooldownConfig.getLong(key, 0L);
        long remaining = expireAt - System.currentTimeMillis();
        return Math.max(0L, remaining);
    }

    public void setCooldown(UUID uuid, String kitName) {
        int days = plugin.getConfig().getInt("kits." + kitName.toLowerCase() + ".cooldown-days",
                plugin.getConfig().getInt("default-cooldown-days", 7));
        long expireAt = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days);
        cooldownConfig.set(uuid.toString() + "." + kitName.toLowerCase(), expireAt);
        saveCooldowns();
    }

    public String formatDuration(long millis) {
        long days = TimeUnit.MILLISECONDS.toDays(millis);
        millis -= TimeUnit.DAYS.toMillis(days);
        long hours = TimeUnit.MILLISECONDS.toHours(millis);
        millis -= TimeUnit.HOURS.toMillis(hours);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis);
        millis -= TimeUnit.MINUTES.toMillis(minutes);
        long seconds = TimeUnit.MILLISECONDS.toSeconds(millis);

        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append("d ");
        if (hours > 0) sb.append(hours).append("h ");
        if (minutes > 0) sb.append(minutes).append("m ");
        if (days == 0 && hours == 0 && minutes == 0) sb.append(seconds).append("s");
        return sb.toString().trim();
    }

    public void claimKit(Player player, String kitName) {
        String key = kitName.toLowerCase();
        if (!kitExists(key)) {
            player.sendMessage(getMessage("kit-not-found", Map.of("kit", kitName)));
            return;
        }

        String displayName = color(plugin.getConfig().getString("kits." + key + ".display-name", kitName));
        String permission = plugin.getConfig().getString("kits." + key + ".permission", "minxkits." + key);

        if (!player.hasPermission(permission) && !player.hasPermission("minxkits.admin")) {
            player.sendMessage(getMessage("no-permission", Map.of("kit", displayName)));
            return;
        }

        if (!player.hasPermission("minxkits.admin")) {
            long remaining = getRemainingCooldown(player.getUniqueId(), key);
            if (remaining > 0) {
                player.sendMessage(getMessage("cooldown", Map.of(
                        "kit", displayName,
                        "time", formatDuration(remaining)
                )));
                return;
            }
        }

        List<ItemStack> items = getKitItems(key);
        boolean dropped = false;
        for (ItemStack item : items) {
            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
            if (!leftover.isEmpty()) {
                dropped = true;
                for (ItemStack drop : leftover.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                }
            }
        }

        if (!player.hasPermission("minxkits.admin")) {
            setCooldown(player.getUniqueId(), key);
        }

        player.sendMessage(getMessage("claimed", Map.of("kit", displayName)));
        if (dropped) {
            player.sendMessage(getMessage("inventory-full", null));
        }
    }
}
