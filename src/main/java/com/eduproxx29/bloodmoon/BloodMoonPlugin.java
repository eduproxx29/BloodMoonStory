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
        getLogger().info("BloodMoonStory activado correctamente.");
    }

    @Override
    public void onDisable() {
        if (bossManager != null) bossManager.cleanup();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage("§cUso: /apocalipsis <prologo|drop|dia7|libro|stop|status>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "prologo" -> {
                bossManager.spawnColossus();
                sender.sendMessage("§aColoso invocado en el pueblo.");
            }
            case "drop" -> {
                int num = args.length >= 2 ? Integer.parseInt(args[1]) : 1;
                eventManager.spawnSupplyDrop(num);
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
            case "stop" -> {
                bossManager.cleanup();
                eventManager.stopEvent(false);
                sender.sendMessage("§eEvento de Luna Roja detenido y limpiado.");
            }
            case "status" -> {
                sender.sendMessage("§6Activo: §f" + eventManager.isActive() + " §6| Libros entregados: §f" + getConfig().getInt("books-delivered", 0) + "/10");
            }
            default -> sender.sendMessage("§cSubcomando desconocido.");
        }
        return true;
    }
}
