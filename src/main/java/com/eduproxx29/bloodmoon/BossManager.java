private void buildDesertTower(Location base) {
        World w = base.getWorld();
        if (w == null) return;
        int bx = base.getBlockX();
        int by = base.getBlockY();
        int bz = base.getBlockZ();

        // 1. Limpiar y crear base del Templo del Desierto (21x21)
        for (int y = 0; y <= 14; y++) {
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    Block b = w.getBlockAt(bx + x, by + y, bz + z);
                    if (y == 0) {
                        b.setType(Material.SANDSTONE);
                    } else {
                        b.setType(Material.AIR);
                    }
                }
            }
        }

        // 2. Pirámide escalonada central
        for (int step = 0; step < 5; step++) {
            int y = 4 + step;
            int r = 6 - step;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    boolean edge = (Math.abs(x) == r || Math.abs(z) == r);
                    if (edge || step == 4) {
                        w.getBlockAt(bx + x, by + y, bz + z).setType(Material.SANDSTONE);
                    }
                }
            }
        }
        // Hueco superior clásico de la pirámide
        w.getBlockAt(bx, by + 8, bz).setType(Material.AIR);

        // 3. Paredes principales (y = 1..3)
        for (int y = 1; y <= 3; y++) {
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    boolean wall = (Math.abs(x) == 7 || Math.abs(z) == 7);
                    if (wall) {
                        // Entrada frontal (sur: z == 7)
                        if (z == 7 && Math.abs(x) <= 1 && y <= 2) {
                            w.getBlockAt(bx + x, by + y, bz + z).setType(Material.AIR);
                        } else {
                            w.getBlockAt(bx + x, by + y, bz + z).setType(Material.CUT_SANDSTONE);
                        }
                    }
                }
            }
        }

        // 4. Dos Torres frontales (izquierda y derecha) con patrón naranja de terracota
        int[] towerXs = {-8, 8};
        for (int tx : towerXs) {
            for (int y = 1; y <= 9; y++) {
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        boolean wall = (Math.abs(x) == 2 || Math.abs(z) == 2);
                        boolean corner = (Math.abs(x) == 2 && Math.abs(z) == 2);
                        Block b = w.getBlockAt(bx + tx + x, by + y, bz + 7 + z);
                        if (y == 9) {
                            if (!corner) b.setType(Material.SANDSTONE);
                        } else if (wall) {
                            // Patrón naranja en las caras frontales/laterales
                            boolean isPattern = (y >= 2 && y <= 6) && (
                                    (Math.abs(x) == 0 && Math.abs(z) == 2 && (y == 2 || y == 4 || y == 6)) ||
                                    (Math.abs(x) == 1 && Math.abs(z) == 2 && (y == 3 || y == 5)) ||
                                    (Math.abs(z) == 0 && Math.abs(x) == 2 && (y == 2 || y == 4 || y == 6))
                            );
                            b.setType(isPattern ? Material.ORANGE_TERRACOTTA : Material.SANDSTONE);
                        } else {
                            b.setType(Material.AIR);
                        }
                    }
                }
            }
        }

        // 5. Llenar de 6 Spawners de Zombies rápidos adentro y en las torres
        int[][] spawners = {
                {0, 1, 3}, {4, 1, 0}, {-4, 1, 0},
                {0, 1, -4}, {-8, 1, 7}, {8, 1, 7}
        };
        for (int[] sp : spawners) {
            Block sBlock = w.getBlockAt(bx + sp[0], by + sp[1], bz + sp[2]);
            sBlock.setType(Material.SPAWNER);
            if (sBlock.getState() instanceof org.bukkit.block.CreatureSpawner cs) {
                cs.setSpawnedType(EntityType.ZOMBIE);
                cs.setMinSpawnDelay(40);
                cs.setMaxSpawnDelay(100);
                cs.setSpawnCount(4);
                cs.setMaxNearbyEntities(24);
                cs.setRequiredPlayerRange(36);
                cs.setDelay(20);
                cs.update();
            }
        }

        // 6. Cofre con el Libro #10 y loot extra en el centro
        Block chestBlock = w.getBlockAt(bx, by + 1, bz);
        chestBlock.setType(Material.CHEST);
        if (chestBlock.getState() instanceof Chest chest) {
            chest.getInventory().addItem(loreBooks.createBook(10));
            chest.getInventory().addItem(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 3));
            chest.getInventory().addItem(new ItemStack(Material.BLAZE_ROD, 12));
            chest.getInventory().addItem(new ItemStack(Material.ENDER_PEARL, 16));
        }

        // Antorchas de alma para iluminar el interior
        w.getBlockAt(bx - 2, by + 2, bz - 2).setType(Material.SOUL_TORCH);
        w.getBlockAt(bx + 2, by + 2, bz - 2).setType(Material.SOUL_TORCH);
    }

    private void removeDesertTower() {
        World w = eventManager.getEventWorld();
        if (w == null) return;
        int bx = plugin.getConfig().getInt("boss-arena.x", -753);
        int by = plugin.getConfig().getInt("boss-arena.y", 66);
        int bz = plugin.getConfig().getInt("boss-arena.z", 109);

        for (int y = 0; y <= 14; y++) {
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    w.getBlockAt(bx + x, by + y, bz + z).setType(Material.AIR);
                }
            }
        }
    }
