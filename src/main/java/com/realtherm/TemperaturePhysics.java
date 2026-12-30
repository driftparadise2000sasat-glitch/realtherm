package com.realtherm;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterials;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

public class TemperaturePhysics {
    public static float calculateOutdoorTemp(World world, BlockPos pos) {
        Biome biome = world.getBiome(pos).value();
        float ambient = biome.getTemperature() * 22.0f + 5.0f;
        if (pos.getY() > 64) ambient -= (pos.getY() - 64) * 0.065f;
        else if (pos.getY() < 40) ambient = ambient * 0.3f + 13.0f * 0.7f;
        long timeOfDay = world.getTimeOfDay() % 24000;
        if (timeOfDay > 13000 && timeOfDay < 23000) {
            float nightFactor = (float) Math.sin(((timeOfDay - 13000) / 10000.0) * Math.PI);
            ambient -= nightFactor * 12.0f;
        }
        if (world.isRaining() && world.isSkyVisible(pos)) ambient -= 4.0f;
        ambient += calculateBlockHeat(world, pos);
        return ambient;
    }

    public static void updatePlayerTemperature(ServerPlayerEntity player, RealThermMod.TemperatureData data, float ambient) {
        if (player.isTouchingWaterOrRain()) data.wetness = Math.min(1.0f, data.wetness + 0.08f);
        else data.wetness = Math.max(0.0f, data.wetness - (ambient > 25 ? 0.04f : 0.01f));
        data.ambientTemp = ambient;
        float insulation = calculateInsulation(player) * (1.0f - data.wetness * 0.65f);
        float targetBodyTemp = 37.0f + ((ambient - 22.0f) * 0.18f * (1.0f - insulation));
        if (player.isSprinting()) targetBodyTemp += 0.8f;
        data.bodyTemp += (targetBodyTemp - data.bodyTemp) * 0.025f;
        data.bodyTemp = Math.max(25.0f, Math.min(44.0f, data.bodyTemp));
    }

    private static float calculateBlockHeat(World world, BlockPos center) {
        float totalHeat = 0.0f;
        for (int x = -5; x <= 5; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -5; z <= 5; z++) {
                    BlockState state = world.getBlockState(center.add(x, y, z));
                    Block block = state.getBlock();
                    float power = 0.0f;
                    if (block == Blocks.CAMPFIRE && state.get(Properties.LIT)) power = 18.0f;
                    else if (block == Blocks.LAVA) power = 32.0f;
                    else if (block == Blocks.FIRE) power = 22.0f;
                    else if ((block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE || block == Blocks.SMOKER) && state.get(Properties.LIT)) power = 14.0f;
                    else if (block == Blocks.TORCH || block == Blocks.WALL_TORCH) power = 4.0f;
                    else if (block == Blocks.ICE || block == Blocks.PACKED_ICE || block == Blocks.BLUE_ICE) power = -3.0f;
                    if (power != 0.0f) totalHeat += power / (float) Math.max(1.0, x * x + y * y + z * z);
                }
            }
        }
        return Math.max(-15.0f, Math.min(35.0f, totalHeat));
    }

    private static float calculateInsulation(ServerPlayerEntity player) {
        float insulation = 0.0f;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getEquippedStack(slot);
            if (stack.getItem() instanceof ArmorItem armor) {
                if (armor.getMaterial() == ArmorMaterials.LEATHER) insulation += 0.21f;
                else if (armor.getMaterial() == ArmorMaterials.IRON || armor.getMaterial() == ArmorMaterials.GOLD) insulation += 0.06f;
                else insulation += 0.12f;
            }
        }
        return Math.min(0.85f, insulation);
    }

    public static void applyMedicalEffects(ServerPlayerEntity player, RealThermMod.TemperatureData data) {
        float t = data.bodyTemp;
        if (t < 35.0f) player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0, false, false, true));
        if (t < 33.5f) {
            player.setFrozenTicks(Math.min(player.getMinFreezeDamageTicks() + 40, player.getFrozenTicks() + 20));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 0, false, false, true));
        }
        if (t < 31.0f) player.damage(player.getDamageSources().freeze(), 1.0f);
        if (t > 38.5f) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 40, 0, false, false, true));
            player.getHungerManager().addExhaustion(0.15f);
        }
        if (t > 40.0f) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 60, 0, false, false, true));
            player.damage(player.getDamageSources().onFire(), 1.0f);
        }
    }
}
