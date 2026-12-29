package com.eduproxx29.bloodmoon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Random;

public class EventManager implements Listener {

    private final BloodMoonPlugin plugin;
    private final LoreBooks loreBooks;
    private final Random random = new Random();
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private BukkitRunnable schedulerTask;
    private String lastMinuteChecked = "";
    private int minutesSinceNormalDrop = 0;
    private boolean prologoLaunched = false;
    private boolean day7Launched = false;

    public EventManager(BloodMoonPlugin plugin, LoreBooks loreBooks) {
        this.plugin = plugin;
        this.loreBooks = loreBooks;
    }

    public boolean isActive() {
        return plugin.getConfig().getBoolean("active", false);
    }

    public void startScheduler(BossManager bossManager) {
        if (schedulerTask != null) schedulerTask.cancel();

        schedulerTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!plugin.getConfig().getBoolean("schedule.enabled", true)) return;

                ZoneId zone = ZoneId.of(plugin.getConfig().getString("timezone", "America/Lima"));
                LocalDateTime now = LocalDateTime.now(zone);
                String nowStr = now.format(formatter);

                if (nowStr.equals(lastMinuteChecked)) return;
                lastMinuteChecked = nowStr;

                String startStr = plugin.getConfig().getString("schedule.start", "2027-01-04 21:00");
                String day7Str = plugin.getConfig().getString("schedule.day7", "2027-01-10 21:00");

                if (!isActive() && !prologoLaunched && nowStr.equals(startStr)) {
                    prologoLaunched = true;
                    bossManager.spawnColossus();
                    Bukkit.broadcast(Component.text("§8§l[TORMENTA] §7¡Es la hora! El Coloso ha llegado al pueblo."));
                }

                if (isActive()) {
                    int interval = plugin.getConfig().getInt("schedule.normal-drop-minutes", 30);
                    minutesSinceNormalDrop++;
                    if (minutesSinceNormalDrop >= interval) {
                        minutesSinceNormalDrop = 0;
                        spawnNormalDrop();
                    }

                    int superHour = plugin.getConfig().getInt("schedule.super-drop-hour", 21);
                    int superMin = plugin.getConfig().getInt("schedule.super-drop-minute", 0);
                    boolean isSuperDropTime = (now.getHour() == 15 || now.getHour() == superHour)
                            && now.getMinute() == superMin
                            && !nowStr.equals(day7Str);

                    if (isSuperDropTime) {
                        int nextBook = plugin.getConfig().getInt("next-book", 1);
                        if (nextBook <= 9) {
                            spawnSuperDrop(nextBook);
                            plugin.getConfig().set("next-book", nextBook + 1);
                            plugin.saveConfig();
                        }
                    }

                    if (!day7Launched && nowStr.equals(day7Str)) {
                        day7Launched = true;
                        bossManager.startDay7Climax();
                    }
                }
            }
        };
        schedulerTask.runTaskTimer(plugin, 20L, 400L);
    }

    public void stopScheduler() {
        if (schedulerTask != null) schedulerTask.cancel();
    }

    public void startBloodMoon() {
        plugin.getConfig().set("active", true);
        plugin.getConfig().set("current-day", 1);
        plugin.getConfig().set("books-delivered", 0);
        plugin.getConfig().set("next-book", 1);
        plugin.saveConfig();
        minutesSinceNormalDrop = 0;

        World world = getEventWorld();
        if (world != null) {
            world.setTime(18000L);
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            world.setStorm(true);
            world.setThundering(true);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.7f);
            p.showTitle(Title.title(
                    Component.text("§8§lTORMENTA DE CENIZA"),
                    Component.text("§6La caída del Coloso desató la plaga. Sobrevive 7 días.")
            ));
        }

        Bukkit.broadcast(Component.text("§8§l[TORMENTA DE CENIZA] §7Caerán suministros cada 30 min y un §6SuperDrop infestado §7cada día a las 3:00 p. m. y 9:00 p. m."));
    }

    public void stopEvent(boolean victory) {
        plugin.getConfig().set("active", false);
        plugin.getConfig().set("current-day", 0);
        plugin.getConfig().set("books-delivered", 0);
        plugin.saveConfig();
        prologoLaunched = false;
        day7Launched = false;

        World world = getEventWorld();
        if (world != null) {
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
            world.setGameRule(GameRule.DO_WEATHER_CYCLE, true);
            world.setTime(1000L);
            world.setStorm(false);
            world.setThundering(false);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.removePotionEffect(PotionEffectType.NIGHT_VISION);
            if (victory) {
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                p.showTitle(Title.title(
                        Component.text("§6§l¡CIELOS DESPEJADOS!"),
                        Component.text("§eEl Rey Zombie ha caído. La tormenta se ha disipado.")
                ));
            }
        }
    }

    // Drop normal cada 30 min
    public void spawnNormalDrop() {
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
            ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
            sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 4);
            sword.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
            sword.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 1);

            ItemStack bow = new ItemStack(Material.BOW);
            bow.addUnsafeEnchantment(Enchantment.POWER, 4);
            bow.addUnsafeEnchantment(Enchantment.INFINITY, 1);
            bow.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);

            inv.addItem(sword);
            inv.addItem(bow);
            inv.addItem(new ItemStack(Material.BLAZE_ROD, 6));
            inv.addItem(new ItemStack(Material.ENDER_PEARL, 8));
            inv.addItem(new ItemStack(Material.GOLDEN_APPLE, 4));
            inv.addItem(new ItemStack(Material.DIAMOND, 8));
            inv.addItem(new ItemStack(Material.EXPERIENCE_BOTTLE, 24));
            inv.addItem(new ItemStack(Material.ARROW, 32));
        }

        Bukkit.broadcast(Component.text(
                "§e§l[DROP] §f¡Suministros con equipo encantado en §aX: " + x + " Y: " + y + " Z: " + z + "§f!"
        ));
    }

    // SuperDrop agresivo: 4 Spawners rápidos + Horda inmediata de 8 zombies equipados
    public void spawnSuperDrop(int bookNumber) {
        World world = getEventWorld();
        if (world == null) return;

        int baseX = plugin.getConfig().getInt("boss-arena.x", -753);
        int baseZ = plugin.getConfig().getInt("boss-arena.z", 109);
        int x = baseX + random.nextInt(241) - 120;
        int z = baseZ + random.nextInt(241) - 120;
        int y = world.getHighestBlockYAt(x, z) + 1;

        Location loc = new Location(world, x, y, z);
        world.strikeLightningEffect(loc);
        Block block = loc.getBlock();
        block.setType(Material.CHEST);

        if (block.getState() instanceof Chest chest) {
            Inventory inv = chest.getInventory();
            inv.addItem(loreBooks.createBook(bookNumber));

            ItemStack nSword = new ItemStack(Material.NETHERITE_SWORD);
            nSword.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
            nSword.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
            nSword.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 2);
            nSword.addUnsafeEnchantment(Enchantment.LOOTING, 3);
            nSword.addUnsafeEnchantment(Enchantment.MENDING, 1);

            ItemStack chestplate = new ItemStack(Material.NETHERITE_CHESTPLATE);
            chestplate.addUnsafeEnchantment(Enchantment.PROTECTION, 4);
            chestplate.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
            chestplate.addUnsafeEnchantment(Enchantment.MENDING, 1);

            ItemStack pick = new ItemStack(Material.NETHERITE_PICKAXE);
            pick.addUnsafeEnchantment(Enchantment.EFFICIENCY, 5);
            pick.addUnsafeEnchantment(Enchantment.FORTUNE, 3);
            pick.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
            pick.addUnsafeEnchantment(Enchantment.MENDING, 1);

            inv.addItem(nSword);
            inv.addItem(chestplate);
            inv.addItem(pick);
            inv.addItem(new ItemStack(Material.BLAZE_ROD, 16));
            inv.addItem(new ItemStack(Material.ENDER_PEARL, 16));
            inv.addItem(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 4));
            inv.addItem(new ItemStack(Material.VILLAGER_SPAWN_EGG, 2));
            inv.addItem(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
            inv.addItem(new ItemStack(Material.DIAMOND_BLOCK, 3));
            inv.addItem(new ItemStack(Material.EXPERIENCE_BOTTLE, 48));
        }

        // 4 Spawners súper agresivos rodeando el cofre
        int[][] offsets = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] off : offsets) {
            Location sLoc = loc.clone().add(off[0], 0, off[1]);
            Block spawnerBlock = sLoc.getBlock();
            spawnerBlock.setType(Material.SPAWNER);
            if (spawnerBlock.getState() instanceof CreatureSpawner spawner) {
                spawner.setSpawnedType(EntityType.ZOMBIE);
                spawner.setMinSpawnDelay(40);   // cada 2 segundos
                spawner.setMaxSpawnDelay(100);  // máximo 5 segundos
                spawner.setSpawnCount(4);       // 4 zombies por ronda
                spawner.setMaxNearbyEntities(24);
                spawner.setRequiredPlayerRange(32);
                spawner.setDelay(20);
                spawner.update();
            }
        }

        // Horda inmediata de 8 zombies agresivos custodiando el cofre
        for (int i = 0; i < 8; i++) {
            double ox = (random.nextDouble() * 6) - 3;
            double oz = (random.nextDouble() * 6) - 3;
            world.spawn(loc.clone().add(ox, 0, oz), Zombie.class, mob -> {
                mob.setAdult();
                mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
                mob.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 0, false, false));
                AttributeInstance follow = mob.getAttribute(Attribute.FOLLOW_RANGE);
                if (follow != null) follow.setBaseValue(48.0);
                EntityEquipment eq = mob.getEquipment();
                if (eq != null) {
                    eq.setHelmet(new ItemStack(Material.IRON_HELMET));
                    eq.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
                    eq.setItemInMainHand(new ItemStack(Material.IRON_SWORD));
                }
            });
        }

        Bukkit.broadcast(Component.text(
                "§6§l[SUPERDROP] §e¡Ha caído la §6Crónica #" + bookNumber +
                " §erodeada de §44 Spawners y una horda de infectados §een §fX: " + x + " Y: " + y + " Z: " + z + "§e!"
        ));
    }

    @EventHandler
    public void onPlayerSleep(PlayerBedEnterEvent event) {
        if (isActive()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§c§l[TORMENTA] §7No puedes dormir mientras la Tormenta de Ceniza esté activa.");
        }
    }

    public World getEventWorld() {
        return Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
    }
}
