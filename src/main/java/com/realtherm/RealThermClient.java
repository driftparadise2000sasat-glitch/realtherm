package com.realtherm;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class RealThermClient implements ClientModInitializer {
    private static float bodyTemp = 37.0f, ambientTemp = 20.0f, wetness = 0.0f, smokeLevel = 0.0f;
    private static boolean enclosed = false;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(RealThermMod.TEMP_SYNC_PACKET, (client, handler, buf, responseSender) -> {
            float b = buf.readFloat(), a = buf.readFloat(), w = buf.readFloat(), s = buf.readFloat();
            boolean enc = buf.readBoolean();
            client.execute(() -> { bodyTemp = b; ambientTemp = a; wetness = w; smokeLevel = s; enclosed = enc; });
        });

        HudRenderCallback.EVENT.register((DrawContext context, float tickDelta) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.options.hudHidden) return;
            boolean holdingThermometer = client.player.getMainHandStack().getItem() == RealThermMod.THERMOMETER
                    || client.player.getOffHandStack().getItem() == RealThermMod.THERMOMETER;
            if (!holdingThermometer) return;

            int x = client.getWindow().getScaledWidth() / 2 - 60;
            int y = client.getWindow().getScaledHeight() - 56;
            int color = ambientTemp < 0 ? 0x55FFFF : (ambientTemp > 28 ? 0xFFAA00 : 0xFFFFFF);
            String label = String.format("%s | %.1f°C | Тело: %.1f°C | Дым: %d%%",
                    enclosed ? "Дом" : "Улица", ambientTemp, bodyTemp, (int)(smokeLevel * 100));
            context.drawTextWithShadow(client.textRenderer, label, x, y, color);
        });
    }
}
