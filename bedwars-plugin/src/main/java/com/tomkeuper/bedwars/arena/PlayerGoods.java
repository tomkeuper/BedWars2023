/*
 * BedWars2023 - A bed wars mini-game.
 * Copyright (C) 2024 Tomas Keuper
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Contact e-mail: contact@fyreblox.com
 */

package com.tomkeuper.bedwars.arena;

import com.tomkeuper.bedwars.BedWars;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.*;

import static com.tomkeuper.bedwars.BedWars.plugin;

/**
 * This is where player stuff are stored so he can have them back after a game
 */
class PlayerGoods {

    private UUID uuid;
    private int level, foodLevel;
    private double health, healthscale;
    private float exp;
    private HashMap<Integer, ItemStack> items = new HashMap<>();
    private List<PotionEffect> potions = new ArrayList<>();
    private ItemStack[] armor;
    private HashMap<Integer, ItemStack> enderchest = new HashMap<>();
    private GameMode gamemode;
    private boolean allowFlight, flying;
    private String displayName, tabName;

    PlayerGoods(Player p, boolean prepare){
        this(p, prepare, false, false);
    }

    PlayerGoods(Player p, boolean prepare, boolean rejoin) {
        this(p, prepare, rejoin, false);
    }

    private PlayerGoods(Player p, boolean prepare, boolean rejoin, boolean allowDuringRejoin) {
        BedWars.debug("Creating PlayerGoods for player " + p.getUniqueId() + " rejoin: " + rejoin + ".");
        // Do not overwrite an existing snapshot
        if (hasGoods(p)) {
            plugin.getLogger().severe("Skipping PlayerGoods creation for " + p.getName() + " because a snapshot already exists.");
            return;
        }

        // Rejoin/in-game safety: avoid snapshotting (and avoid touching inventories) while actively playing
        try {
            boolean isRejoin = !allowDuringRejoin && ReJoin.exists(p);
            com.tomkeuper.bedwars.api.arena.IArena currentArena = Arena.getArenaByPlayer(p);
            boolean inGamePhase = currentArena != null
                    && currentArena.getStatus() == com.tomkeuper.bedwars.api.arena.GameState.playing;
            if (isRejoin || inGamePhase) {
                BedWars.debug("Skipping PlayerGoods creation for " + p.getName() + " due to rejoin/in-game detection.");
                return;
            }
        } catch (Throwable t) {
            // best-effort detection; on failure continue with normal snapshot
        }
        this.uuid = p.getUniqueId();
        this.level = p.getLevel();
        this.exp = p.getExp();
        this.health = p.getHealth();
        this.healthscale = p.getHealthScale();
        this.foodLevel = p.getFoodLevel();
        playerGoods.put(p.getUniqueId(), this);
        ItemStack[] invContents = p.getInventory().getContents();
        if (invContents != null) {
            for (int x = 0; x < invContents.length; x++) {
                ItemStack i = invContents[x];
                if (i != null && i.getType() != Material.AIR) {
                    items.put(x, i.clone());
                }
            }
        }
        for (PotionEffect ef : p.getActivePotionEffects()) {
            potions.add(ef);
            if (prepare) p.removePotionEffect(ef.getType());
        }
        ItemStack[] armorContents = p.getInventory().getArmorContents();
        if (armorContents != null) {
            armor = new ItemStack[armorContents.length];
            for (int i = 0; i < armorContents.length; i++) {
                if (armorContents[i] != null) {
                    armor[i] = armorContents[i].clone();
                }
            }
        }

        if (!rejoin) {
            ItemStack[] ecContents = p.getEnderChest().getContents();
            if (ecContents != null) {
                for (int x2 = 0; x2 < ecContents.length; x2++) {
                    ItemStack i = ecContents[x2];
                    if (i != null && i.getType() != Material.AIR) {
                        enderchest.put(x2, i.clone());
                    }
                }
            }
        }

        this.gamemode = p.getGameMode();
        this.allowFlight = p.getAllowFlight();
        this.flying = p.isFlying();
        this.tabName = p.getPlayerListName();
        this.displayName = p.getDisplayName();

        /* prepare for arena */
        if (prepare) {
            p.setExp(0);
            p.setLevel(0);
            p.setHealthScale(20);
            p.setHealth(20);
            p.setFoodLevel(20);
            for (PotionEffect potion: p.getActivePotionEffects()) {
                p.removePotionEffect(potion.getType());
            }
            p.getInventory().clear();
            p.getInventory().setArmorContents(null);
            if (!rejoin) {
                p.getEnderChest().clear();
            }
            p.setGameMode(GameMode.SURVIVAL);
            p.setAllowFlight(false);
            p.setFlying(false);
        }
    }

    /**
     * Safely create a PlayerGoods snapshot when needed.
     * - Returns existing snapshot if present.
     * - Skips creation during rejoin or active playing phases.
     * - Otherwise creates and returns a new snapshot.
     */
    static PlayerGoods createIfNeeded(Player p, boolean prepare) {
        // If there's already a snapshot, return it as-is
        PlayerGoods existing = getPlayerGoods(p);
        if (existing != null) {
            BedWars.debug("PlayerGoods already exists for " + p.getName() + ", returning existing snapshot.");
            return existing;
        }

        // Rejoin/in-game detection (starting is a pre-game lobby state where new players still join)
        boolean skip;
        try {
            boolean isRejoin = ReJoin.exists(p);
            com.tomkeuper.bedwars.api.arena.IArena currentArena = Arena.getArenaByPlayer(p);
            boolean inGamePhase = currentArena != null
                    && currentArena.getStatus() == com.tomkeuper.bedwars.api.arena.GameState.playing;
            skip = isRejoin || inGamePhase;
        } catch (Throwable t) {
            skip = false; // be conservative and allow snapshot if detection failed
        }

        if (skip) {
            BedWars.debug("Skipping PlayerGoods snapshot creation for " + p.getName() + " (rejoin/in-game).");
            return null;
        }

        // Safe to create a new snapshot
        return new PlayerGoods(p, prepare);
    }

    /**
     * Safely create a PlayerGoods snapshot when a player is rejoining an ongoing arena
     * from outside the arena (before being re-added to Arena#arenaByPlayer).
     */
    static PlayerGoods createForReJoin(Player p, boolean prepare) {
        PlayerGoods existing = getPlayerGoods(p);
        if (existing != null) {
            BedWars.debug("PlayerGoods already exists for " + p.getName() + ", returning existing snapshot.");
            return existing;
        }

        boolean inGamePhase;
        try {
            com.tomkeuper.bedwars.api.arena.IArena currentArena = Arena.getArenaByPlayer(p);
            inGamePhase = currentArena != null
                    && currentArena.getStatus() == com.tomkeuper.bedwars.api.arena.GameState.playing;
        } catch (Throwable t) {
            inGamePhase = false;
        }

        if (inGamePhase) {
            BedWars.debug("Skipping PlayerGoods snapshot creation on rejoin for " + p.getName() + " (already in playing arena).");
            return null;
        }

        return new PlayerGoods(p, prepare, false, true);
    }

    /**
     * a list where you can get PlayerGoods by player
     */
    private static HashMap<UUID, PlayerGoods> playerGoods = new HashMap<>();

    /**
     * check if a player has a vault
     */
    static boolean hasGoods(Player p) {
        return playerGoods.containsKey(p.getUniqueId());
    }

    /**
     * get a player vault
     */
    static PlayerGoods getPlayerGoods(Player p) {
        return playerGoods.get(p.getUniqueId());
    }

    /**
     * restore player
     */
    void restore() {
        restore(uuid != null ? Bukkit.getPlayer(uuid) : null);
    }

    /**
     * restore player using a direct Player reference when available (e.g. during disconnect)
     */
    void restore(Player target) {
        if (uuid == null) return;
        BedWars.debug("Restoring PlayerGoods for player " + uuid.toString());
        Player player = target != null ? target : Bukkit.getPlayer(uuid);
        playerGoods.remove(uuid);
        if (player == null) {
            uuid = null;
            items = null;
            potions = null;
            armor = null;
            enderchest = null;
            return;
        }


        for (PotionEffect pf : player.getActivePotionEffects()) {
            player.removePotionEffect(pf.getType());
        }
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.setLevel(level);
        player.setExp(exp);
        player.setHealthScale(healthscale);
        try {
            player.setHealth(health);
        } catch (Exception e){
            BedWars.plugin.getLogger().severe("Something went wrong when restoring player health: "+health+". Giving default of: 20");
            player.setHealth(20);
        }
        player.setFoodLevel(foodLevel);

        if (!items.isEmpty()) {
            for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
                player.getInventory().setItem(entry.getKey(), entry.getValue().clone());
            }
            player.updateInventory();
            items.clear();
        }
        if (!potions.isEmpty()) {
            for (PotionEffect pe : potions) {
                player.addPotionEffect(pe);
            }
            potions.clear();
        }
        player.getEnderChest().clear();
        if (!enderchest.isEmpty()) {
            for (Map.Entry<Integer, ItemStack> entry : enderchest.entrySet()) {
                player.getEnderChest().setItem(entry.getKey(), entry.getValue().clone());
            }
            enderchest.clear();
        }
        player.getInventory().setArmorContents(armor);
        player.setGameMode(gamemode);
        player.setAllowFlight(allowFlight);
        player.setFlying(flying);

        if (displayName != null && !displayName.equals(player.getDisplayName())) {
            player.setDisplayName(displayName);
        }
        if (tabName != null && !tabName.equals(player.getPlayerListName())) {
            player.setPlayerListName(tabName);
        }

        uuid = null;
        items = null;
        potions = null;
        armor = null;
        enderchest = null;
    }

}
