package com.realtherm;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class RealThermMod implements ModInitializer {
    public static final String MOD_ID = "realtherm";
    public static final Identifier TEMP_SYNC_PACKET = new Identifier(MOD_ID, "temp_sync");
    public static final Item THERMOMETER = new ThermometerItem(new FabricItemSettings().maxCount(1));
    public static final Map<UUID, TemperatureData> PLAYER_TEMPS = new HashMap<>();

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, new Identifier(MOD_ID, "thermometer"), THERMOMETER);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(content -> content.add(THERMOMETER));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 10 != 0) return;
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (player.isCreative() || player.isSpectator()) continue;
                TemperatureData data = PLAYER_TEMPS.computeIfAbsent(player.getUuid(), id -> new TemperatureData(37.0f, 0.0f));
                float outdoorTemp = TemperaturePhysics.calculateOutdoorTemp(player.getWorld(), player.getBlockPos());
                RoomAtmosphereManager.updateAtmosphere(player, outdoorTemp);
                RoomAtmosphereManager.RoomState room = RoomAtmosphereManager.PLAYER_ROOM_STATES.get(player.getUuid());
                float effectiveAmbient = (room != null && room.isEnclosed) ? room.indoorTemp : outdoorTemp;
                TemperaturePhysics.updatePlayerTemperature(player, data, effectiveAmbient);
                TemperaturePhysics.applyMedicalEffects(player, data);

                PacketByteBuf buf = PacketByteBufs.create();
                buf.writeFloat(data.bodyTemp);
                buf.writeFloat(data.ambientTemp);
                buf.writeFloat(data.wetness);
                buf.writeFloat(room != null ? room.smokeLevel : 0.0f);
                buf.writeBoolean(room != null && room.isEnclosed);
                ServerPlayNetworking.send(player, TEMP_SYNC_PACKET, buf);
            }
        });
    }

    public static class TemperatureData {
        public float bodyTemp;
        public float ambientTemp;
        public float wetness;
        public TemperatureData(float bodyTemp, float wetness) {
            this.bodyTemp = bodyTemp;
            this.ambientTemp = 20.0f;
            this.wetness = wetness;
        }
    }
}
