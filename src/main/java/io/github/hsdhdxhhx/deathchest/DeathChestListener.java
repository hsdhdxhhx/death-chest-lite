package io.github.hsdhdxhhx.deathchest;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class DeathChestListener implements Listener {

    private static final String PERM_USE = "deathchest.use";
    private static final String PERM_BYPASS = "deathchest.bypass";

    private final DeathChestLitePlugin plugin;
    private final ChestManager chestManager;

    public DeathChestListener(DeathChestLitePlugin plugin, ChestManager chestManager) {
        this.plugin = plugin;
        this.chestManager = chestManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (event.getKeepInventory()) {
            return;
        }
        if (!player.hasPermission(PERM_USE)) {
            return;
        }
        if (chestManager.isWorldDisabled(player.getWorld())) {
            return;
        }

        List<ItemStack> drops = event.getDrops();
        List<ItemStack> itemsToStore = new ArrayList<>();
        for (ItemStack item : drops) {
            if (item != null && !item.getType().isAir()) {
                itemsToStore.add(item.clone());
            }
        }
        if (itemsToStore.isEmpty()) {
            return;
        }

        Block primaryBlock = chestManager.findSafeLocation(player.getLocation());
        if (primaryBlock == null) {
            return;
        }

        chestManager.placeContainerBlock(primaryBlock);
        if (!(primaryBlock.getState() instanceof Container primaryContainer)) {
            return;
        }

        List<ItemStack> overflow = storeItems(primaryContainer.getInventory(), itemsToStore);
        chestManager.registerChest(primaryBlock, player);

        if (!overflow.isEmpty()) {
            Block secondaryBlock = chestManager.findAdjacentSafeLocation(primaryBlock);
            if (secondaryBlock != null) {
                chestManager.placeContainerBlock(secondaryBlock);
                if (secondaryBlock.getState() instanceof Container secondaryContainer) {
                    overflow = storeItems(secondaryContainer.getInventory(), overflow);
                    chestManager.registerChest(secondaryBlock, player);
                }
            }
        }

        drops.clear();
        if (!overflow.isEmpty()) {
            drops.addAll(overflow);
        }

        String coords = String.format(
                "Death chest placed at %d, %d, %d in %s",
                primaryBlock.getX(),
                primaryBlock.getY(),
                primaryBlock.getZ(),
                primaryBlock.getWorld().getName()
        );
        player.sendMessage(Component.text(coords, NamedTextColor.YELLOW));
    }

    private List<ItemStack> storeItems(Inventory inventory, List<ItemStack> items) {
        List<ItemStack> remaining = new ArrayList<>();
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            var leftover = inventory.addItem(item);
            if (!leftover.isEmpty()) {
                remaining.addAll(leftover.values());
            }
        }
        return remaining;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        DeathChestData data = chestManager.getChest(block);
        if (data == null) {
            return;
        }

        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        if (data.isProtected(now) && !data.isOwner(player.getUniqueId()) && !player.hasPermission(PERM_BYPASS)) {
            event.setCancelled(true);
            long remaining = data.remainingProtectionSeconds(now);
            player.sendMessage(Component.text(
                    "This death chest belongs to " + data.ownerName() + " and is protected for " + remaining + "s.",
                    NamedTextColor.RED
            ));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        DeathChestData data = chestManager.getChest(block);
        if (data == null) {
            return;
        }

        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        if (data.isProtected(now) && !data.isOwner(player.getUniqueId()) && !player.hasPermission(PERM_BYPASS)) {
            event.setCancelled(true);
            long remaining = data.remainingProtectionSeconds(now);
            player.sendMessage(Component.text(
                    "This death chest belongs to " + data.ownerName() + " and is protected for " + remaining + "s.",
                    NamedTextColor.RED
            ));
            return;
        }

        chestManager.unregisterChest(block);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        Inventory inventory = event.getInventory();
        InventoryHolder holder = inventory.getHolder();
        if (!(holder instanceof Container container)) {
            return;
        }

        Block block = container.getBlock();
        DeathChestData data = chestManager.getChest(block);
        if (data == null) {
            return;
        }

        if (!inventory.isEmpty()) {
            return;
        }

        // Delay removal by one tick so inventory close completes cleanly.
        Bukkit.getScheduler().runTask(plugin, () -> {
            DeathChestData current = chestManager.getChest(block);
            if (current == null) {
                return;
            }
            if (block.getState() instanceof Container latestContainer && latestContainer.getInventory().isEmpty()) {
                chestManager.removeChestBlock(current, false);
                chestManager.save();
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        filterProtectedBlocks(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        filterProtectedBlocks(event.blockList());
    }

    private void filterProtectedBlocks(List<Block> blocks) {
        long now = System.currentTimeMillis();
        Iterator<Block> iterator = blocks.iterator();
        while (iterator.hasNext()) {
            Block block = iterator.next();
            DeathChestData data = chestManager.getChest(block);
            if (data != null && data.isProtected(now)) {
                iterator.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryMoveItem(InventoryMoveItemEvent event) {
        InventoryHolder sourceHolder = event.getSource().getHolder();
        if (!(sourceHolder instanceof Container container)) {
            return;
        }
        DeathChestData data = chestManager.getChest(container.getBlock());
        if (data != null && data.isProtected(System.currentTimeMillis())) {
            event.setCancelled(true);
        }
    }
}
