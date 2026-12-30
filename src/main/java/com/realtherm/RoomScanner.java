package com.realtherm;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import java.util.*;

public class RoomScanner {
    private static final int MAX_ROOM_BLOCKS = 300;
    public static class RoomInfo {
        public boolean isEnclosed = false;
        public int volume = 0, litFurnaces = 0, unventedFurnaces = 0, maxSmokeY = 0, minFloorY = 0;
        public Set<BlockPos> airBlocks = new HashSet<>();
    }
    public static RoomInfo scanRoom(World world, BlockPos startPos) {
        RoomInfo info = new RoomInfo();
        Queue<BlockPos> queue = new LinkedList<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(startPos); visited.add(startPos);
        info.minFloorY = startPos.getY(); info.maxSmokeY = startPos.getY();
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            info.airBlocks.add(current); info.volume++;
            if (current.getY() > info.maxSmokeY) info.maxSmokeY = current.getY();
            if (current.getY() < info.minFloorY) info.minFloorY = current.getY();
            if (info.volume > MAX_ROOM_BLOCKS || world.isSkyVisible(current)) { info.isEnclosed = false; return info; }
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = current.offset(dir);
                if (visited.contains(neighbor)) continue;
                BlockState state = world.getBlockState(neighbor);
                Block block = state.getBlock();
                if (isHeatSource(block, state)) {
                    info.litFurnaces++;
                    if (!hasChimney(world, neighbor)) info.unventedFurnaces++;
                }
                if (state.isAir() || !state.isSolidBlock(world, neighbor)) {
                    if (state.contains(Properties.OPEN) && !state.get(Properties.OPEN)) continue;
                    visited.add(neighbor); queue.add(neighbor);
                }
            }
        }
        info.isEnclosed = true;
        return info;
    }
    private static boolean isHeatSource(Block block, BlockState state) {
        return (block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE || block == Blocks.SMOKER || block == Blocks.CAMPFIRE)
                && state.contains(Properties.LIT) && state.get(Properties.LIT);
    }
    private static boolean hasChimney(World world, BlockPos furnacePos) {
        BlockPos check = furnacePos.up();
        for (int i = 0; i < 20; i++) {
            if (world.isSkyVisible(check)) return true;
            BlockState state = world.getBlockState(check);
            if (state.isAir() || state.getBlock() == Blocks.IRON_BARS || (state.contains(Properties.OPEN) && state.get(Properties.OPEN))) check = check.up();
            else return false;
        }
        return false;
    }
}
