package com.minxsmp.minxkits;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class KitGUI implements Listener {

    private final MinxKitsPlugin plugin;
    private final KitManager kitManager;
    private final Map<Integer, String> slotToKit = new HashMap<>();

    public KitGUI(MinxKitsPlugin plugin, KitManager kitManager) {
        this.plugin = plugin;
        this.kitManager = kitManager;
    }

    public void openMainMenu(Player player) {
        String title = kitManager.color(
                plugin.getConfig().getString("branding.gui-title", "&#00E5FF&lMinxKits &8| &7Select a Kit")
        );
        Inventory inv = Bukkit.createInventory(null, 27, title);

        // Background filler glass panes
        ItemStack filler = createItem(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, filler);
        }

        slotToKit.clear();
        ConfigurationSection kitsSection = plugin.getConfig().getConfigurationSection("kits");
        if (kitsSection != null) {
            for (String kitKey : kitsSection.getKeys(false)) {
                String path = "kits." + kitKey;
                int slot = plugin.getConfig().getInt(path + ".slot", 13);
                if (slot < 0 || slot >= 27) continue;

                String iconName = plugin.getConfig().getString(path + ".icon", "WHITE_SHULKER_BOX");
                Material iconMat = Material.matchMaterial(iconName.toUpperCase());
                if (iconMat == null) iconMat = Material.WHITE_SHULKER_BOX;

                String displayName = kitManager.color(
                        plugin.getConfig().getString(path + ".display-name", kitKey)
                );
                String permission = plugin.getConfig().getString(path + ".permission", "minxkits." + kitKey);

                List<String> lore = new ArrayList<>();
                for (String line : plugin.getConfig().getStringList(path + ".lore")) {
                    lore.add(kitManager.color(line));
                }

                // Dynamic status line
                lore.add("");
                boolean hasPerm = player.hasPermission(permission) || player.hasPermission("minxkits.admin");
                if (!hasPerm) {
                    lore.add(kitManager.color("&cStatus: &4Locked (No Permission)"));
                } else {
                    long remaining = kitManager.getRemainingCooldown(player.getUniqueId(), kitKey);
                    if (remaining > 0 && !player.hasPermission("minxkits.admin")) {
                        lore.add(kitManager.color("&cCooldown: &e" + kitManager.formatDuration(remaining)));
                    } else {
                        lore.add(kitManager.color("&aStatus: &2Ready to Claim!"));
                    }
                }

                inv.setItem(slot, createItem(iconMat, displayName, lore));
                slotToKit.put(slot, kitKey);
            }
        }

        player.openInventory(inv);
    }

    public void openPreviewMenu(Player player, String kitKey) {
        String displayName = kitManager.color(
                plugin.getConfig().getString("kits." + kitKey + ".display-name", kitKey)
        );
        String previewTitle = kitManager.color(
                plugin.getConfig().getString("branding.preview-title", "&#00E5FF&lPreview: &f{kit}")
                        .replace("{kit}", displayName)
        );

        Inventory preview = Bukkit.createInventory(null, 54, previewTitle);
        List<ItemStack> items = kitManager.getKitItems(kitKey);
        int index = 0;
        for (ItemStack item : items) {
            if (index >= 45) break;
            preview.setItem(index++, item.clone());
        }

        // Bottom row filler
        ItemStack filler = createItem(Material.BLACK_STAINED_GLASS_PANE, " ", null);
        for (int i = 45; i < 54; i++) {
            preview.setItem(i, filler);
        }

        // Back button
        ItemStack back = createItem(Material.ARROW, kitManager.color("&c« Back to Kits"),
                List.of(kitManager.color("&7Click to return to the kit menu.")));
        preview.setItem(49, back);

        player.openInventory(preview);
    }

    private ItemStack createItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null) {
                meta.setLore(lore);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        String title = event.getView().getTitle();
        String mainTitle = kitManager.color(
                plugin.getConfig().getString("branding.gui-title", "&#00E5FF&lMinxKits &8| &7Select a Kit")
        );
        String previewBase = kitManager.color(
                plugin.getConfig().getString("branding.preview-title", "&#00E5FF&lPreview: &f{kit}")
                        .split("\\{kit}")[0]
        );

        if (title.equals(mainTitle)) {
            event.setCancelled(true);
            if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) return;

            String kitKey = slotToKit.get(event.getRawSlot());
            if (kitKey == null) return;

            if (event.isRightClick()) {
                openPreviewMenu(player, kitKey);
            } else {
                player.closeInventory();
                kitManager.claimKit(player, kitKey);
            }
        } else if (!previewBase.isEmpty() && title.startsWith(previewBase)) {
            event.setCancelled(true);
            if (event.getRawSlot() == 49) {
                openMainMenu(player);
            }
        }
    }
}
