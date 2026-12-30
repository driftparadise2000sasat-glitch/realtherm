package com.realtherm;

import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import java.util.*;

public class RoomAtmosphereManager {
    public static final Map<UUID, RoomState> PLAYER_ROOM_STATES = new HashMap<>();
    public static class RoomState {
        public float indoorTemp = 0.0f, smokeLevel = 0.0f;
        public boolean isEnclosed = false;
    }
    public static void updateAtmosphere(ServerPlayerEntity player, float outdoorTemp) {
        ServerWorld world = (ServerWorld) player.getWorld();
        RoomScanner.RoomInfo room = RoomScanner.scanRoom(world, player.getBlockPos());
        RoomState state = PLAYER_ROOM_STATES.computeIfAbsent(player.getUuid(), id -> new RoomState());
        state.isEnclosed = room.isEnclosed;
        if (!room.isEnclosed) {
            state.smokeLevel = Math.max(0.0f, state.smokeLevel - 0.1f);
            state.indoorTemp = outdoorTemp;
            return;
        }
        float baseHouseTemp = outdoorTemp < 0 ? outdoorTemp + 10.0f : outdoorTemp;
        if (outdoorTemp < -10.0f) baseHouseTemp = Math.max(baseHouseTemp, -2.0f);
        float heatingBonus = (room.litFurnaces * 28.0f) / Math.max(10.0f, room.volume / 15.0f);
        float targetIndoorTemp = Math.min(35.0f, baseHouseTemp + heatingBonus);
        state.indoorTemp += (targetIndoorTemp - state.indoorTemp) * 0.04f;
        if (room.unventedFurnaces > 0) {
            float smokeGain = (room.unventedFurnaces * 0.06f) / Math.max(1.0f, room.volume / 30.0f);
            state.smokeLevel = Math.min(1.0f, state.smokeLevel + smokeGain);
        } else {
            state.smokeLevel = Math.max(0.0f, state.smokeLevel - 0.02f);
        }
        if (state.smokeLevel > 0.05f) {
            int roomHeight = Math.max(1, room.maxSmokeY - room.minFloorY);
            double smokeLayerBottomY = room.maxSmokeY - (roomHeight * state.smokeLevel);
            for (BlockPos airPos : room.airBlocks) {
                if (airPos.getY() >= smokeLayerBottomY && world.random.nextFloat() < 0.25f) {
                    world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, airPos.getX() + 0.5, airPos.getY() + 0.5, airPos.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0.01);
                }
            }
            if (player.getEyeY() >= smokeLayerBottomY) player.damage(player.getDamageSources().inWall(), 1.0f);
        }
    }
}
