package com.eduproxx29.bloodmoon;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class BloodMoonPlugin extends JavaPlugin {

    private LoreBooks loreBooks;
    private EventManager eventManager;
    private BossManager bossManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.loreBooks = new LoreBooks(this);
        this.eventManager = new EventManager(this, loreBooks);
        this.bossManager = new BossManager(this, eventManager, loreBooks);

        getServer().getPluginManager().registerEvents(eventManager, this);
        getServer().getPluginManager().registerEvents(bossManager, this);

        eventManager.startScheduler(bossManager);
        getLogger().info("BloodMoonStory v1.1 (con horario automatico) activado.");
    }

    @Override
    public void onDisable() {
        if (eventManager != null) eventManager.stopScheduler();
        if (bossManager != null) bossManager.cleanup();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage("§cUso: /apocalipsis <prologo|normaldrop|superdrop|dia7|libro|setinicio|setdia7|stop|status>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "prologo" -> {
                bossManager.spawnColossus();
                sender.sendMessage("§aColoso invocado en el pueblo.");
            }
            case "normaldrop" -> {
                eventManager.spawnNormalDrop();
                sender.sendMessage("§aDrop normal lanzado.");
            }
            case "superdrop" -> {
                int num = args.length >= 2 ? Integer.parseInt(args[1]) : 1;
                eventManager.spawnSuperDrop(num);
                sender.sendMessage("§aSuperDrop #" + num + " + Miniboss de 5 bloques lanzados.");
            }
            case "dia7" -> {
                bossManager.startDay7Climax();
                sender.sendMessage("§aClímax del Día 7 iniciado.");
            }
            case "libro" -> {
                if (sender instanceof Player p && args.length >= 2) {
                    int num = Integer.parseInt(args[1]);
                    p.getInventory().addItem(loreBooks.createBook(num));
                    p.sendMessage("§aRecibiste la Crónica #" + num);
                }
            }
            case "setinicio" -> {
                if (args.length >= 3) {
                    String dateTime = args[1] + " " + args[2];
                    getConfig().set("schedule.start", dateTime);
                    saveConfig();
                    sender.sendMessage("§aInicio programado para: §f" + dateTime + " (America/Lima)");
                } else {
                    sender.sendMessage("§cUso: /apocalipsis setinicio YYYY-MM-DD HH:MM");
                }
            }
            case "setdia7" -> {
                if (args.length >= 3) {
                    String dateTime = args[1] + " " + args[2];
                    getConfig().set("schedule.day7", dateTime);
                    saveConfig();
                    sender.sendMessage("§aClímax Día 7 programado para: §f" + dateTime + " (America/Lima)");
                } else {
                    sender.sendMessage("§cUso: /apocalipsis setdia7 YYYY-MM-DD HH:MM");
                }
            }
            case "stop" -> {
                bossManager.cleanup();
                eventManager.stopEvent(false);
                sender.sendMessage("§eEvento de Luna Roja detenido y limpiado.");
            }
            case "status" -> {
                sender.sendMessage("§6Activo: §f" + eventManager.isActive()
                        + " §6| Inicio: §f" + getConfig().getString("schedule.start")
                        + " §6| Día 7: §f" + getConfig().getString("schedule.day7")
                        + " §6| Libros: §f" + getConfig().getInt("books-delivered", 0) + "/10");
            }
            default -> sender.sendMessage("§cSubcomando desconocido.");
        }
        return true;
    }
}
