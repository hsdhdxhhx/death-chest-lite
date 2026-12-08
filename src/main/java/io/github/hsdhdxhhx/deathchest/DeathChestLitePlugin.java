package io.github.hsdhdxhhx.deathchest;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public class DeathChestLitePlugin extends JavaPlugin {

    private ChestManager chestManager;
    private BukkitTask expirationTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.chestManager = new ChestManager(this);
        this.chestManager.load();

        getServer().getPluginManager().registerEvents(new DeathChestListener(this, chestManager), this);

        PluginCommand command = getCommand("deathchest");
        if (command != null) {
            DeathChestCommand executor = new DeathChestCommand(this, chestManager);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        this.expirationTask = getServer().getScheduler().runTaskTimer(
                this,
                chestManager::tickExpirations,
                100L,
                100L
        );
    }

    @Override
    public void onDisable() {
        if (expirationTask != null) {
            expirationTask.cancel();
            expirationTask = null;
        }
        if (chestManager != null) {
            chestManager.save();
        }
    }
}
