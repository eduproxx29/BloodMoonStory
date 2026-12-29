package com.eduproxx29.bloodmoon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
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

                // Evitar ejecutar dos veces en el mismo minuto
                if (nowStr.equals(lastMinuteChecked)) return;
                lastMinuteChecked = nowStr;

                String startStr = plugin.getConfig().getString("schedule.start", "2027-01-04 21:00");
                String day7Str = plugin.getConfig().getString("schedule.day7", "2027-01-10 21:00");

                // 1. Inicio automático del evento (Prólogo / Coloso)
                if (!isActive() && !prologoLaunched && nowStr.equals(startStr)) {
                    prologoLaunched = true;
                    bossManager.spawnColossus();
                    Bukkit.broadcast(Component.text("§4§l[EVENTO] §c¡Es la hora! El Coloso ha llegado al pueblo."));
                }

                // 2. Si el evento ya está activo:
                if (isActive()) {
                    // Drop normal cada X minutos (30 min por defecto)
                    int interval = plugin.getConfig().getInt("schedule.normal-drop-minutes", 30);
                    minutesSinceNormalDrop++;
                    if (minutesSinceNormalDrop >= interval) {
                        minutesSinceNormalDrop = 0;
                        spawnNormalDrop();
                    }

                    // SuperDrop diario a las 21:00 con Libro + Miniboss de 5 bloques
                    int superHour = plugin.getConfig().getInt("schedule.super-drop-hour", 21);
                    int superMin = plugin.getConfig().getInt("schedule.super-drop-minute", 0);
                    if (now.getHour() == superHour && now.getMinute() == superMin && !nowStr.equals(day7Str)) {
                        int nextBook = plugin.getConfig().getInt("next-book", 1);
                        if (nextBook <= 9) {
                            spawnSuperDrop(nextBook);
                            plugin.getConfig().set("next-book", nextBook + 1);
                            plugin.saveConfig();
                        }
                    }

                    // 3. Día 7 a las 21:00 -> Clímax Final
                    if (!day7Launched && nowStr.equals(day7Str)) {
                        day7Launched = true;
                        bossManager.startDay7Climax();
                    }
                }
            }
        };
        // Revisa cada 20 segundos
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

        Bukkit.broadcast(Component.text("§4§l[LUNA ROJA] §7Caerán suministros cada 30 min y un §6SuperDrop + Miniboss §7cada noche a las 9:00 p. m."));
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

    // Drop normal cada 30 min (sin libro, solo buen loot)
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
            inv.addItem(new ItemStack(Material.GOLDEN_APPLE, 2));
            inv.addItem(new ItemStack(Material.IRON_INGOT, 12));
            inv.addItem(new ItemStack(Material.ARROW, 24));
            inv.addItem(new ItemStack(Material.COOKED_BEEF, 16));
            if (random.nextBoolean()) {
                inv.addItem(new ItemStack(Material.DIAMOND, 2));
            }
        }

        Bukkit.broadcast(Component.text(
                "§e§l[DROP] §f¡Suministros en §aX: " + x + " Y: " + y + " Z: " + z + "§f!"
        ));
    }

   // Drop normal cada 30 min con mejor loot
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
            sword.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SHARPNESS, 3);
            ItemStack pick = new ItemStack(Material.DIAMOND_PICKAXE);
            pick.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.EFFICIENCY, 3);
            pick.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING, 2);

            inv.addItem(sword);
            inv.addItem(pick);
            inv.addItem(new ItemStack(Material.GOLDEN_APPLE, 4));
            inv.addItem(new ItemStack(Material.DIAMOND, 6));
            inv.addItem(new ItemStack(Material.IRON_INGOT, 24));
            inv.addItem(new ItemStack(Material.EXPERIENCE_BOTTLE, 16));
            inv.addItem(new ItemStack(Material.ARROW, 48));
        }

        Bukkit.broadcast(Component.text(
                "§e§l[DROP] §f¡Suministros con equipo encantado en §aX: " + x + " Y: " + y + " Z: " + z + "§f!"
        ));
    }

    // SuperDrop diario con Crónica + Loot épico + 2 Spawners de Zombies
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
            nSword.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SHARPNESS, 5);
            nSword.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING, 3);
            nSword.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.FIRE_ASPECT, 2);

            ItemStack chestplate = new ItemStack(Material.DIAMOND_CHESTPLATE);
            chestplate.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.PROTECTION, 4);
            chestplate.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING, 3);

            inv.addItem(nSword);
            inv.addItem(chestplate);
            inv.addItem(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 3));
            inv.addItem(new ItemStack(Material.VILLAGER_SPAWN_EGG, 2));
            inv.addItem(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
            inv.addItem(new ItemStack(Material.DIAMOND_BLOCK, 2));
            inv.addItem(new ItemStack(Material.EXPERIENCE_BOTTLE, 32));
        }

        // Colocar 2 Spawners de Zombies rodeando el SuperDrop
        int[][] offsets = {{3, 0}, {-3, 0}};
        for (int[] off : offsets) {
            Location sLoc = loc.clone().add(off[0], 0, off[1]);
            Block spawnerBlock = sLoc.getBlock();
            spawnerBlock.setType(Material.SPAWNER);
            if (spawnerBlock.getState() instanceof org.bukkit.block.CreatureSpawner spawner) {
                spawner.setSpawnedType(org.bukkit.entity.EntityType.ZOMBIE);
                spawner.setDelay(40);
                spawner.update();
            }
        }

        Bukkit.broadcast(Component.text(
                "§6§l[SUPERDROP] §e¡Ha caído un §6SuperDrop con la Crónica #" + bookNumber +
                " §erodeado de §4Spawners de Zombies §een §fX: " + x + " Y: " + y + " Z: " + z + "§e!"
        ));
    }
    public World getEventWorld() {
        return Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
    }
}
