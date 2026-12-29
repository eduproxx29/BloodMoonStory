package com.eduproxx29.bloodmoon;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public class BossManager implements Listener {

    private final BloodMoonPlugin plugin;
    private final EventManager eventManager;
    private final LoreBooks loreBooks;

    private final NamespacedKey roleKey;
    private BossBar bossBar;
    private Zombie activeKing;
    private IronGolem activeGolem;
    private BukkitRunnable abilityTask;

    public BossManager(BloodMoonPlugin plugin, EventManager eventManager, LoreBooks loreBooks) {
        this.plugin = plugin;
        this.eventManager = eventManager;
        this.loreBooks = loreBooks;
        this.roleKey = new NamespacedKey(plugin, "bloodmoon_role");
    }

    public void spawnColossus() {
        World world = eventManager.getEventWorld();
        if (world == null) return;

        Location loc = new Location(world,
                plugin.getConfig().getDouble("colossus-spawn.x", -835),
                plugin.getConfig().getDouble("colossus-spawn.y", 68),
                plugin.getConfig().getDouble("colossus-spawn.z", 111)
        );

        world.spawn(loc, Zombie.class, z -> {
            z.setAdult();
            z.customName(Component.text("§6§lColoso de la Plaga"));
            z.setCustomNameVisible(true);
            z.getPersistentDataContainer().set(roleKey, PersistentDataType.STRING, "COLOSSUS");
            setScale(z, 5.5);
            setMaxHealth(z, 180.0);
            setFollowRange(z, 64.0);
            equipBossGear(z);
            z.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 1, false, false));
            z.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
        });

        world.strikeLightningEffect(loc);
        Bukkit.broadcast(Component.text("§6§l[ALERTA] §e¡Un gigante de 10 bloques con armadura de oro y espada de diamante ha aparecido en el pueblo!"));
    }

    public void startDay7Climax() {
        World world = eventManager.getEventWorld();
        if (world == null) return;

        Location arenaLoc = new Location(world,
                plugin.getConfig().getDouble("boss-arena.x", -753),
                plugin.getConfig().getDouble("boss-arena.y", 66),
                plugin.getConfig().getDouble("boss-arena.z", 109)
        );

       Location golemLoc = new Location(world,
                plugin.getConfig().getDouble("golem-spawn.x", -868),
                plugin.getConfig().getDouble("golem-spawn.y", 70),
                plugin.getConfig().getDouble("golem-spawn.z", 246)
        );

        // Construir la Torre del Desierto en la base del Rey Zombie
        buildDesertTower(arenaLoc);

        activeKing = world.spawn(arenaLoc.clone().add(8, 0, 0), Zombie.class, z -> {
            z.setAdult();
            z.customName(Component.text("§4§lRey Zombie"));
            z.setCustomNameVisible(true);
            z.getPersistentDataContainer().set(roleKey, PersistentDataType.STRING, "KING");
            setScale(z, 5.5);
            setMaxHealth(z, 1000.0);
            setFollowRange(z, 64.0);
            equipBossGear(z);
            z.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
            z.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 1, false, false));
            z.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
        });

        if (bossBar != null) bossBar.removeAll();
        bossBar = Bukkit.createBossBar("§4§lRey Zombie", BarColor.RED, BarStyle.SEGMENTED_10);
        for (Player p : Bukkit.getOnlinePlayers()) bossBar.addPlayer(p);

        plugin.getConfig().set("books-delivered", 0);
        plugin.saveConfig();

        activeGolem = world.spawn(golemLoc, IronGolem.class, g -> {
            g.customName(Component.text("§b§lGólem Celestial §7(0/10 libros)"));
            g.setCustomNameVisible(true);
            g.setAI(false);
            g.setInvulnerable(true);
            g.getPersistentDataContainer().set(roleKey, PersistentDataType.STRING, "GOLEM_SLEEPING");
            setScale(g, 2.0);
        });

        world.strikeLightningEffect(golemLoc);
        world.spawnParticle(Particle.CLOUD, golemLoc.clone().add(0, 1, 0), 40, 1.5, 0.5, 1.5, 0.05);
        world.strikeLightningEffect(arenaLoc);
        Bukkit.broadcast(Component.text("§4§l[DÍA 7] §c¡Se ha alzado la Torre del Desierto y el Rey Zombie ha renacido! Encuentren el 10° libro en la torre y despierten al Gólem."));
        startKingAbilities();
    }

    private void buildDesertTower(Location base) {
        World w = base.getWorld();
        if (w == null) return;
        int bx = base.getBlockX();
        int by = base.getBlockY();
        int bz = base.getBlockZ();

        int height = 12;
        for (int y = 0; y <= height; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    Block b = w.getBlockAt(bx + x, by + y, bz + z);
                    boolean isWall = (Math.abs(x) == 3 || Math.abs(z) == 3);
                    boolean isCorner = (Math.abs(x) == 3 && Math.abs(z) == 3);
                    boolean isFloor = (y == 0 || y == height);

                    if (isFloor) {
                        b.setType(Material.CUT_SANDSTONE);
                    } else if (isCorner) {
                        b.setType(Material.RED_SANDSTONE);
                    } else if (isWall) {
                        if (y <= 2 && x == 0 && z == 3) {
                            b.setType(Material.AIR); // Entrada sur
                        } else {
                            b.setType(Material.SANDSTONE);
                        }
                    } else {
                        b.setType(Material.AIR);
                    }
                }
            }
        }

        // Antorchas y cofre con el Libro #10 en el piso de la torre
        w.getBlockAt(bx - 2, by + 2, bz - 2).setType(Material.SOUL_TORCH);
        w.getBlockAt(bx + 2, by + 2, bz - 2).setType(Material.SOUL_TORCH);
        Block chestBlock = w.getBlockAt(bx, by + 1, bz);
        chestBlock.setType(Material.CHEST);
        if (chestBlock.getState() instanceof Chest chest) {
            chest.getInventory().addItem(loreBooks.createBook(10));
            chest.getInventory().addItem(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2));
        }
    }

    private void startKingAbilities() {
        if (abilityTask != null) abilityTask.cancel();
        abilityTask = new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (activeKing == null || activeKing.isDead()) {
                    cancel();
                    return;
                }

                AttributeInstance maxHpAttr = activeKing.getAttribute(Attribute.MAX_HEALTH);
                if (maxHpAttr != null && bossBar != null) {
                    double progress = Math.max(0.0, Math.min(1.0, activeKing.getHealth() / maxHpAttr.getValue()));
                    bossBar.setProgress(progress);
                }

                ticks += 20;

                // Cada 4 segundos: flechas de fuego
                if (ticks % 80 == 0) {
                    Player target = getNearestPlayer(activeKing.getLocation(), 55);
                    if (target != null) {
                        Location eye = activeKing.getEyeLocation();
                        Vector dir = target.getEyeLocation().toVector().subtract(eye.toVector()).normalize().multiply(1.9);
                        Arrow arrow = activeKing.getWorld().spawnArrow(eye, dir, 1.9f, 3.0f);
                        arrow.setFireTicks(200);
                        arrow.setShooter(activeKing);
                        activeKing.getWorld().playSound(eye, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.8f);
                    }
                }

                // Cada 8 segundos: rayos
                if (ticks % 160 == 0) {
                    Player target = getNearestPlayer(activeKing.getLocation(), 55);
                    if (target != null) {
                        target.getWorld().strikeLightning(target.getLocation());
                        Bukkit.broadcast(Component.text("§c§l[REY ZOMBIE] §7¡El cielo responde a mi ira!"));
                    }
                }

                // Cada 18 segundos: invocar 4 zombies adultos
                if (ticks % 360 == 0) {
                    for (int i = 0; i < 4; i++) {
                        activeKing.getWorld().spawn(activeKing.getLocation().add(i - 1, 0, 2), Zombie.class, Zombie::setAdult);
                    }
                }
            }
        };
        abilityTask.runTaskTimer(plugin, 20L, 20L);
    }

    @EventHandler
    public void onGolemInteract(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof IronGolem golem)) return;
        String role = golem.getPersistentDataContainer().get(roleKey, PersistentDataType.STRING);
        if (!"GOLEM_SLEEPING".equals(role)) return;

        ItemStack item = event.getPlayer().getInventory().getItemInMainHand();
        int bookId = loreBooks.getBookId(item);
        if (bookId == -1) return;

        event.setCancelled(true);
        item.setAmount(item.getAmount() - 1);

        int delivered = plugin.getConfig().getInt("books-delivered", 0) + 1;
        plugin.getConfig().set("books-delivered", delivered);
        plugin.saveConfig();

        golem.getWorld().playSound(golem.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0f, 1.0f + (delivered * 0.08f));
        golem.customName(Component.text("§b§lGólem Celestial §7(" + delivered + "/10 libros)"));

        if (delivered >= 10) {
            activateBerserker(golem);
        }
    }

    private void activateBerserker(IronGolem golem) {
        golem.getPersistentDataContainer().set(roleKey, PersistentDataType.STRING, "GOLEM_BERSERKER");
        golem.setAI(true);
        golem.setInvulnerable(false);
        golem.customName(Component.text("§c§lGólem BERSERKER"));
        setScale(golem, 2.5);
        setMaxHealth(golem, 800.0);
        golem.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 3, false, false));
        golem.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1, false, false));
        golem.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, 1, false, false));

        if (activeKing != null && !activeKing.isDead()) {
            golem.setTarget(activeKing);
        }

        golem.getWorld().strikeLightningEffect(golem.getLocation());
        Bukkit.broadcast(Component.text("§6§l[¡DESPERTAR!] §eLas 10 Crónicas han sido reunidas. §c§l¡El Gólem BERSERKER se lanza contra el Rey Zombie!"));
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Zombie z)) return;
        String role = z.getPersistentDataContainer().get(roleKey, PersistentDataType.STRING);
        if (role == null) return;

        if ("COLOSSUS".equals(role)) {
            eventManager.startBloodMoon();
        } else if ("KING".equals(role)) {
            if (bossBar != null) bossBar.removeAll();
            if (abilityTask != null) abilityTask.cancel();
            eventManager.stopEvent(true);
        }
    }

    public void cleanup() {
        if (abilityTask != null) abilityTask.cancel();
        if (bossBar != null) bossBar.removeAll();
        if (activeKing != null && !activeKing.isDead()) activeKing.remove();
        if (activeGolem != null && !activeGolem.isDead()) activeGolem.remove();
    }

    private void equipBossGear(Zombie z) {
        EntityEquipment eq = z.getEquipment();
        if (eq == null) return;
        eq.setHelmet(new ItemStack(Material.GOLDEN_HELMET));
        eq.setChestplate(new ItemStack(Material.GOLDEN_CHESTPLATE));
        eq.setLeggings(new ItemStack(Material.GOLDEN_LEGGINGS));
        eq.setBoots(new ItemStack(Material.GOLDEN_BOOTS));

        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
        sword.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 2);
        eq.setItemInMainHand(sword);

        eq.setHelmetDropChance(0f);
        eq.setChestplateDropChance(0f);
        eq.setLeggingsDropChance(0f);
        eq.setBootsDropChance(0f);
        eq.setItemInMainHandDropChance(0f);
    }

    private void setScale(LivingEntity entity, double scale) {
        AttributeInstance attr = entity.getAttribute(Attribute.SCALE);
        if (attr != null) attr.setBaseValue(scale);
    }

    private void setMaxHealth(LivingEntity entity, double health) {
        AttributeInstance attr = entity.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            attr.setBaseValue(health);
            entity.setHealth(health);
        }
    }

    private void setFollowRange(LivingEntity entity, double range) {
        AttributeInstance attr = entity.getAttribute(Attribute.FOLLOW_RANGE);
        if (attr != null) attr.setBaseValue(range);
    }

    private Player getNearestPlayer(Location loc, double radius) {
        Player nearest = null;
        double bestDist = radius * radius;
        for (Player p : loc.getWorld().getPlayers()) {
            double d = p.getLocation().distanceSquared(loc);
            if (d < bestDist) {
                bestDist = d;
                nearest = p;
            }
        }
        return nearest;
    }
}
