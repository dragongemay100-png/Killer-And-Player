package net.killerandplayer.game;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.killerandplayer.KillerAndPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles round rewards and persists reward milestones in the world folder.
 * Hard Life is an optional integration and is never loaded as a hard dependency.
 */
public final class RewardManager {
    private static final Gson GSON = new Gson();
    private static final List<Reward> REWARD_POOL = List.of(
        new Reward(Items.IRON_HELMET, 1, 1, 7),
        new Reward(Items.IRON_CHESTPLATE, 1, 1, 7),
        new Reward(Items.IRON_LEGGINGS, 1, 1, 7),
        new Reward(Items.IRON_BOOTS, 1, 1, 7),
        new Reward(Items.DIAMOND_HELMET, 1, 1, 6),
        new Reward(Items.DIAMOND_CHESTPLATE, 1, 1, 6),
        new Reward(Items.DIAMOND_LEGGINGS, 1, 1, 6),
        new Reward(Items.DIAMOND_BOOTS, 1, 1, 6),
        new Reward(Items.NETHERITE_HELMET, 1, 1, 2),
        new Reward(Items.NETHERITE_CHESTPLATE, 1, 1, 2),
        new Reward(Items.NETHERITE_LEGGINGS, 1, 1, 2),
        new Reward(Items.NETHERITE_BOOTS, 1, 1, 2),
        new Reward(Items.CHAINMAIL_HELMET, 1, 1, 5),
        new Reward(Items.CHAINMAIL_CHESTPLATE, 1, 1, 5),
        new Reward(Items.CHAINMAIL_LEGGINGS, 1, 1, 5),
        new Reward(Items.CHAINMAIL_BOOTS, 1, 1, 5),
        new Reward(Items.GOLDEN_HELMET, 1, 1, 4),
        new Reward(Items.GOLDEN_CHESTPLATE, 1, 1, 4),
        new Reward(Items.GOLDEN_LEGGINGS, 1, 1, 4),
        new Reward(Items.GOLDEN_BOOTS, 1, 1, 4),
        new Reward(Items.LEATHER_HELMET, 1, 1, 3),
        new Reward(Items.LEATHER_CHESTPLATE, 1, 1, 3),
        new Reward(Items.LEATHER_LEGGINGS, 1, 1, 3),
        new Reward(Items.LEATHER_BOOTS, 1, 1, 3),
        new Reward(Items.SHIELD, 1, 1, 8),
        new Reward(Items.ENCHANTED_BOOK, 1, 2, 5),
        new Reward(Items.ANVIL, 1, 1, 3),
        new Reward(Items.ENCHANTING_TABLE, 1, 1, 3),
        new Reward(Items.BOOKSHELF, 4, 12, 5),
        new Reward(Items.LAPIS_LAZULI, 24, 64, 8),
        new Reward(Items.EXPERIENCE_BOTTLE, 12, 32, 7),
        new Reward(Items.DIAMOND, 3, 9, 5),
        new Reward(Items.EMERALD, 4, 12, 5),
        new Reward(Items.IRON_INGOT, 16, 48, 7),
        new Reward(Items.GOLD_INGOT, 12, 32, 6),
        new Reward(Items.NETHERITE_SCRAP, 1, 3, 2),
        new Reward(Items.NETHERITE_INGOT, 1, 1, 1),
        new Reward(Items.DIAMOND_BLOCK, 1, 3, 2),
        new Reward(Items.EMERALD_BLOCK, 1, 3, 2),
        new Reward(Items.IRON_BLOCK, 2, 8, 4),
        new Reward(Items.GOLD_BLOCK, 1, 4, 3),
        new Reward(Items.OBSIDIAN, 8, 24, 5),
        new Reward(Items.CRYING_OBSIDIAN, 4, 12, 3),
        new Reward(Items.GOLDEN_APPLE, 1, 3, 5),
        new Reward(Items.ENCHANTED_GOLDEN_APPLE, 1, 1, 1),
        new Reward(Items.ENDER_PEARL, 4, 12, 5),
        new Reward(Items.SHULKER_SHELL, 1, 3, 3),
        new Reward(Items.SHULKER_BOX, 1, 1, 2),
        new Reward(Items.ENDER_CHEST, 1, 1, 3),
        new Reward(Items.CREEPER_SPAWN_EGG, 1, 1, 1)
    );

    private static MinecraftServer server;
    private static Path saveFile;
    private static int completedRounds;
    private static int pendingHeartRewards;
    private static boolean elytraClaimed;
    private static final Map<UUID, PlayerStats> PLAYER_STATS = new HashMap<>();

    private static final class PlayerStats {
        int gamesPlayed;
        int wins;
        int killerWins;
        int citizenWins;
        int kills;
        int deaths;
    }

    /** Records a participant death and a Killer elimination in persistent world data. */
    public static void recordPlayerDeath(UUID victimId, UUID killerPlayerId) {
        PlayerStats victim = PLAYER_STATS.computeIfAbsent(victimId, ignored -> new PlayerStats());
        victim.deaths++;
        if (killerPlayerId != null) {
            PlayerStats killer = PLAYER_STATS.computeIfAbsent(killerPlayerId, ignored -> new PlayerStats());
            killer.kills++;
        }
        save();
    }

    /** Records persistent per-player statistics for one finished round. */
    public static void recordRoundStats(Map<UUID, GameRole> roles, UUID killerId,
                                        boolean killerWon, boolean citizensWon) {
        for (Map.Entry<UUID, GameRole> entry : roles.entrySet()) {
            UUID playerId = entry.getKey();
            GameRole role = entry.getValue();
            PlayerStats stats = PLAYER_STATS.computeIfAbsent(playerId, ignored -> new PlayerStats());
            stats.gamesPlayed++;

            if (killerWon && playerId.equals(killerId)) {
                stats.wins++;
                stats.killerWins++;
            } else if (citizensWon && role == GameRole.PLAYER) {
                stats.wins++;
                stats.citizenWins++;
            }
        }
        save();
    }

    private RewardManager() {
    }

    public static void registerEvents() {
        ServerLifecycleEvents.SERVER_STARTED.register(currentServer -> {
            server = currentServer;
            saveFile = server.getWorldPath(LevelResource.ROOT).resolve("killer-and-player-rewards.json");
            load();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(currentServer -> save());
    }

    /**
     * Records one naturally completed round and distributes its rewards.
     * Each citizen winner receives two random rewards; the Killer winner receives one.
     */
    public static void completeRound(MinecraftServer currentServer, List<ServerPlayer> winners,
                                     int randomRewardsPerWinner) {
        completedRounds++;
        if (completedRounds % 3 == 0) {
            pendingHeartRewards++;
        }

        for (ServerPlayer winner : winners) {
            for (int i = 0; i < randomRewardsPerWinner; i++) {
                giveRandomReward(winner);
            }
        }

        if (!winners.isEmpty()) {
            deliverPendingHearts(winners);
            deliverOneTimeElytra(winners);
        }

        save();
        KillerAndPlayer.LOGGER.info(
            "Completed round {}. Winners: {}. Elytra claimed: {}.",
            completedRounds, winners.size(), elytraClaimed
        );
    }

    private static void giveRandomReward(ServerPlayer player) {
        Reward reward = chooseReward();
        int amount = ThreadLocalRandom.current().nextInt(reward.minimum(), reward.maximum() + 1);
        giveItem(player, new ItemStack(reward.item(), amount));
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "جائزة القاتل والمواطن: " + amount + " × " + new ItemStack(reward.item()).getHoverName().getString()
        ));
    }

    private static Reward chooseReward() {
        int totalWeight = 0;
        for (Reward reward : REWARD_POOL) {
            totalWeight += reward.weight();
        }

        int selected = ThreadLocalRandom.current().nextInt(totalWeight);
        for (Reward reward : REWARD_POOL) {
            selected -= reward.weight();
            if (selected < 0) {
                return reward;
            }
        }
        return REWARD_POOL.getLast();
    }

    private static void deliverPendingHearts(List<ServerPlayer> winners) {
        if (pendingHeartRewards <= 0 || !FabricLoader.getInstance().isModLoaded("hardlife")) {
            return;
        }

        while (pendingHeartRewards > 0) {
            ServerPlayer recipient = winners.get(ThreadLocalRandom.current().nextInt(winners.size()));
            if (!giveHardLifeHeart(recipient)) {
                return;
            }
            pendingHeartRewards--;
            recipient.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "جائزة هارد لايف: حصلت على قلب حياة."
            ));
        }
    }

    private static boolean giveHardLifeHeart(ServerPlayer player) {
        try {
            Class<?> apiClass = Class.forName(
                "net.dragongemay.hardlife.api.HardLifeApi",
                true,
                RewardManager.class.getClassLoader()
            );
            Method giveHeart = apiClass.getMethod("giveHeart", ServerPlayer.class, int.class);
            Object result = giveHeart.invoke(null, player, 1);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | LinkageError exception) {
            KillerAndPlayer.LOGGER.warn(
                "Hard Life is installed, but its Heart API could not be called. The reward remains pending.",
                exception
            );
            return false;
        }
    }

    private static void deliverOneTimeElytra(List<ServerPlayer> winners) {
        if (completedRounds < 10 || elytraClaimed) {
            return;
        }

        ServerPlayer recipient = winners.get(ThreadLocalRandom.current().nextInt(winners.size()));
        giveItem(recipient, new ItemStack(Items.ELYTRA, 1));
        recipient.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "جائزة خاصة: حصلت على الإليترا النادرة!"
        ));
        elytraClaimed = true;
    }

    private static void giveItem(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            player.drop(stack, false);
        }
    }

    private static void load() {
        completedRounds = 0;
        pendingHeartRewards = 0;
        elytraClaimed = false;
        PLAYER_STATS.clear();
        if (saveFile == null || !Files.exists(saveFile)) {
            return;
        }

        try {
            JsonObject root = JsonParser.parseString(Files.readString(saveFile)).getAsJsonObject();
            completedRounds = Math.max(0, root.has("completedRounds")
                ? root.get("completedRounds").getAsInt() : 0);
            pendingHeartRewards = Math.max(0, root.has("pendingHeartRewards")
                ? root.get("pendingHeartRewards").getAsInt() : 0);
            elytraClaimed = root.has("elytraClaimed") && root.get("elytraClaimed").getAsBoolean();
            if (root.has("playerStats") && root.get("playerStats").isJsonObject()) {
                JsonObject statsObject = root.getAsJsonObject("playerStats");
                for (String playerId : statsObject.keySet()) {
                    try {
                        JsonObject data = statsObject.getAsJsonObject(playerId);
                        PlayerStats stats = new PlayerStats();
                        stats.gamesPlayed = Math.max(0, data.has("gamesPlayed") ? data.get("gamesPlayed").getAsInt() : 0);
                        stats.wins = Math.max(0, data.has("wins") ? data.get("wins").getAsInt() : 0);
                        stats.killerWins = Math.max(0, data.has("killerWins") ? data.get("killerWins").getAsInt() : 0);
                        stats.citizenWins = Math.max(0, data.has("citizenWins") ? data.get("citizenWins").getAsInt() : 0);
                        stats.kills = Math.max(0, data.has("kills") ? data.get("kills").getAsInt() : 0);
                        stats.deaths = Math.max(0, data.has("deaths") ? data.get("deaths").getAsInt() : 0);
                        PLAYER_STATS.put(UUID.fromString(playerId), stats);
                    } catch (RuntimeException invalidEntry) {
                        KillerAndPlayer.LOGGER.warn("Skipping invalid player statistics entry: {}", playerId);
                    }
                }
            }
        } catch (Exception exception) {
            KillerAndPlayer.LOGGER.error("Could not load Killer & Player reward data.", exception);
        }
    }

    private static void save() {
        if (saveFile == null) {
            return;
        }

        JsonObject root = new JsonObject();
        root.addProperty("completedRounds", completedRounds);
        root.addProperty("pendingHeartRewards", pendingHeartRewards);
        root.addProperty("elytraClaimed", elytraClaimed);
        JsonObject statsObject = new JsonObject();
        for (Map.Entry<UUID, PlayerStats> entry : PLAYER_STATS.entrySet()) {
            PlayerStats stats = entry.getValue();
            JsonObject data = new JsonObject();
            data.addProperty("gamesPlayed", stats.gamesPlayed);
            data.addProperty("wins", stats.wins);
            data.addProperty("killerWins", stats.killerWins);
            data.addProperty("citizenWins", stats.citizenWins);
            data.addProperty("kills", stats.kills);
            data.addProperty("deaths", stats.deaths);
            statsObject.add(entry.getKey().toString(), data);
        }
        root.add("playerStats", statsObject);
        try {
            Files.createDirectories(saveFile.getParent());
            Files.writeString(saveFile, GSON.toJson(root));
        } catch (IOException exception) {
            KillerAndPlayer.LOGGER.error("Could not save Killer & Player reward data.", exception);
        }
    }

    private record Reward(Item item, int minimum, int maximum, int weight) {
    }
}
