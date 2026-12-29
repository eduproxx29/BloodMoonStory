package com.eduproxx29.bloodmoon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Random;

public class EventManager implements Listener {

    private final BloodMoonPlugin plugin;
    private final LoreBooks loreBooks;
    private final Random random = new Random();

    public EventManager(BloodMoonPlugin plugin, LoreBooks loreBooks) {
        this.plugin = plugin;
        this.loreBooks = loreBooks;
    }

    public boolean isActive() {
        return plugin.getConfig().getBoolean("active", false);
    }

    public void startBloodMoon() {
        plugin.getConfig().set("active", true);
        plugin.getConfig().set("current-day", 1);
        plugin.getConfig().set("books-delivered", 0);
        plugin.saveConfig();

        World world = getEventWorld();
        if (world != null) {
            world.setTime(18000L);
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            world.setStorm(true);
            world.setThundering(true);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            applyNightVision(p);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.7f);
            p.showTitle(Title.title(
                    Component.text("§4§lLUNA ROJA"),
                    Component.text("§cLa sangre del Coloso apagó el sol. Sobrevive 7 días.")
            ));
        }

        Bukkit.broadcast(Component.text("§4§l[LUNA ROJA] §7El sol ha muerto. Durante 7 días caerán suministros con las crónicas del Rey Zombie."));
    }

    public void stopEvent(boolean victory) {
        plugin.getConfig().set("active", false);
        plugin.getConfig().set("current-day", 0);
        plugin.getConfig().set("books-delivered", 0);
        plugin.saveConfig();

        World world = getEventWorld();
        if (world != null) {
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
            world.setTime(1000L);
            world.setStorm(false);
            world.setThundering(false);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.removePotionEffect(PotionEffectType.NIGHT_VISION);
            if (victory) {
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                p.showTitle(Title.title(
                        Component.text("§6§l¡AMANECER!"),
                        Component.text("§eEl Rey Zombie ha caído. La maldición se ha roto.")
                ));
            }
        }
    }

    public void applyNightVision(Player player) {
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.NIGHT_VISION,
                PotionEffect.INFINITE_DURATION,
                0,
                false,
                false,
                false
        ));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (isActive()) {
            applyNightVision(event.getPlayer());
        }
    }

    public void spawnSupplyDrop(int bookNumber) {
        World world = getEventWorld();
        if (world == null) return;

        int baseX = plugin.getConfig().getInt("boss-arena.x", -753);
        int baseZ = plugin.getConfig().getInt("boss-arena.z", 109);
        int x = baseX + random.nextInt(301) - 150;
        int z = baseZ + random.nextInt(301) - 150;
        int y = world.getHighestBlockYAt(x, z) + 1;

        Location loc = new Location(world, x, y, z);
        world.strikeLightningEffect(loc);
        Block block = loc.getBlock();
        block.setType(Material.CHEST);

        if (block.getState() instanceof Chest chest) {
            Inventory inv = chest.getInventory();
            inv.addItem(loreBooks.createBook(bookNumber));
            inv.addItem(new ItemStack(Material.GOLDEN_APPLE, 3));
            inv.addItem(new ItemStack(Material.DIAMOND, 4));
            inv.addItem(new ItemStack(Material.IRON_INGOT, 16));
            inv.addItem(new ItemStack(Material.ARROW, 32));
        }

        Bukkit.broadcast(Component.text(
                "§6§l[SUMINISTROS] §e¡Ha caído un cofre con la §6Crónica #" + bookNumber +
                " §een §fX: " + x + " Y: " + y + " Z: " + z + "§e!"
        ));
    }

    public World getEventWorld() {
        return Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
    }
}
