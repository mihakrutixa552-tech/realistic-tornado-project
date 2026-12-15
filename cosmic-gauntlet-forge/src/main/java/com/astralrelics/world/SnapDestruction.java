package com.astralrelics.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SnapDestruction {
    private static final int BLOCKS_PER_TICK = 256;
    private static final Map<ServerLevel, Task> TASKS = new HashMap<>();

    private SnapDestruction() {
    }

    public static boolean start(ServerLevel level, ServerPlayer player) {
        if (TASKS.containsKey(level)) {
            return false;
        }

        int chunkX = player.blockPosition().getX() >> 4;
        int chunkZ = player.blockPosition().getZ() >> 4;
        TASKS.put(level, new Task(chunkX, chunkZ, level.getMinBuildHeight(), level.getMaxBuildHeight(),
                player.getUUID()));
        return true;
    }

    public static void tick(ServerLevel level) {
        Task task = TASKS.get(level);
        if (task == null) {
            return;
        }

        int processed = 0;
        while (processed < BLOCKS_PER_TICK && task.cursor < task.totalBlocks()) {
            int index = task.cursor++;
            int y = task.minY + index / 256;
            int column = index % 256;
            int x = task.chunkX * 16 + column % 16;
            int z = task.chunkZ * 16 + column / 16;
            BlockPos pos = new BlockPos(x, y, z);

            if (level.getBlockState(pos).getDestroySpeed(level, pos) >= 0.0F) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            processed++;
        }

        if (task.cursor >= task.totalBlocks()) {
            TASKS.remove(level);
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(task.playerId);
            if (player != null && player.serverLevel() == level) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("message.astralrelics.snap_complete"),
                        false
                );
            }
        }
    }

    private static final class Task {
        private final int chunkX;
        private final int chunkZ;
        private final int minY;
        private final int maxY;
        private final UUID playerId;
        private int cursor;

        private Task(int chunkX, int chunkZ, int minY, int maxY, UUID playerId) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.minY = minY;
            this.maxY = maxY;
            this.playerId = playerId;
        }

        private int totalBlocks() {
            return (maxY - minY) * 256;
        }
    }
}
