
package me.airdrop;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Random;

public class AirDrop extends JavaPlugin implements Listener {

    private final Random random = new Random();
    private BukkitTask countdownTask;
    private BukkitTask despawnTask;
    private Location chestLocation;
    private boolean running = false;
    private int countdown = 10;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("AirDrop enabled!");
    }

    @Override
    public void onDisable() {
        stopEvent();
    }

    private void startCountdown() {
        if (!running) return;

        countdown = getConfig().getInt("countdown-seconds", 10);

        countdownTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (countdown > 0) {
                Bukkit.broadcastMessage("§6[AirDrop] §eAirDrop in §c" + countdown + " §eseconds!");
                countdown--;
            } else {
                countdownTask.cancel();
                spawnAirDrop();
            }
        }, 0L, 20L);
    }

    private void spawnAirDrop() {
        World world = Bukkit.getWorld(getConfig().getString("world", "world"));

        if (world == null) {
            Bukkit.broadcastMessage("§c[AirDrop] World not found!");
            scheduleNextEvent();
            return;
        }

        int minX = getConfig().getInt("min-x", -1000);
        int maxX = getConfig().getInt("max-x", 1000);
        int minZ = getConfig().getInt("min-z", -1000);
        int maxZ = getConfig().getInt("max-z", 1000);

        int x = random.nextInt(maxX - minX + 1) + minX;
        int z = random.nextInt(maxZ - minZ + 1) + minZ;

        Location location = world.getHighestBlockAt(x, z).getLocation().add(0, 1, 0);
        Block block = location.getBlock();

        if (!block.getType().isAir()) {
            scheduleNextEvent();
            return;
        }

        block.setType(Material.CHEST);
        chestLocation = location;

        Chest chest = (Chest) block.getState();
        fillChest(chest);

        Bukkit.broadcastMessage("§a[AirDrop] AirDrop spawned at X: "
                + x + ", Y: " + location.getBlockY() + ", Z: " + z + "!");

        int despawnMinutes = getConfig().getInt("despawn-minutes", 5);

        despawnTask = Bukkit.getScheduler().runTaskLater(this, () -> {
            removeChest();
            Bukkit.broadcastMessage("§c[AirDrop] AirDrop expired!");
        }, despawnMinutes * 60L * 20L);

        scheduleNextEvent();
    }

    private void fillChest(Chest chest) {
        int amount = random.nextInt(6) + 3;

        Material[] loot = {
                Material.DIAMOND,
                Material.EMERALD,
                Material.GOLD_INGOT,
                Material.IRON_INGOT,
                Material.GOLDEN_APPLE,
                Material.EXPERIENCE_BOTTLE,
                Material.ENCHANTED_BOOK,
                Material.ENDER_PEARL
        };

        for (int i = 0; i < amount; i++) {
            Material material = loot[random.nextInt(loot.length)];
            ItemStack item = new ItemStack(material, random.nextInt(4) + 1);

            if (material == Material.ENCHANTED_BOOK) {
                item.addUnsafeEnchantment(Enchantment.SHARPNESS, 2);
            }

            chest.getBlockInventory().addItem(item);
        }

        chest.update();
    }

    @EventHandler
    public void onChestClose(InventoryCloseEvent event) {
        if (chestLocation == null) return;

        if (event.getInventory().getLocation() == null) return;

        if (!event.getInventory().getLocation().equals(chestLocation)) return;

        Bukkit.getScheduler().runTaskLater(this, () -> {
            Block block = chestLocation.getBlock();

            if (block.getType() == Material.CHEST) {
                Chest chest = (Chest) block.getState();

                if (chest.getBlockInventory().isEmpty()) {
                    removeChest();
                    Bukkit.broadcastMessage("§6[AirDrop] AirDrop has been looted!");
                }
            }
        }, 1L);
    }

    private void removeChest() {
        if (despawnTask != null) {
            despawnTask.cancel();
            despawnTask = null;
        }

        if (chestLocation != null) {
            chestLocation.getBlock().setType(Material.AIR);
            chestLocation = null;
        }
    }

    private void scheduleNextEvent() {
        if (!running) return;

        long delay = getConfig().getLong("interval-minutes", 10) * 60L * 20L;
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (running) startCountdown();
        }, delay);
    }

    private void stopEvent() {
        running = false;

        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }

        removeChest();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {

        if (!command.getName().equalsIgnoreCase("airdrop")) return false;

        if (!sender.hasPermission("airdrop.admin")) {
            sender.sendMessage("§cYou don't have permission!");
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("start")) {
            stopEvent();
            running = true;
            sender.sendMessage("§aAirDrop started!");
            startCountdown();
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("stop")) {
            stopEvent();
            sender.sendMessage("§cAirDrop stopped!");
            return true;
        }

        sender.sendMessage("§eUse: /airdrop start or /airdrop stop");
        return true;
    }
}
