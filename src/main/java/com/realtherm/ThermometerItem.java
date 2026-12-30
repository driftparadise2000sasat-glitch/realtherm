package com.realtherm;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class ThermometerItem extends Item {
    public ThermometerItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (!world.isClient) {
            RealThermMod.TemperatureData data = RealThermMod.PLAYER_TEMPS.get(user.getUuid());
            RoomAtmosphereManager.RoomState room = RoomAtmosphereManager.PLAYER_ROOM_STATES.get(user.getUuid());
            if (data != null) {
                String place = (room != null && room.isEnclosed) ? "В помещении" : "На улице";
                int smokePct = room != null ? (int)(room.smokeLevel * 100) : 0;
                user.sendMessage(Text.literal(String.format(
                    "§6[%s] §fСреда: §e%.1f°C §f| Тело: §c%.1f°C §f| Дым: §7%d%%",
                    place, data.ambientTemp, data.bodyTemp, smokePct
                )), true);
            }
        }
        return TypedActionResult.success(user.getStackInHand(hand));
    }
}
