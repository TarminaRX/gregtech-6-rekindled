package gregtech.tool;

import gregtech.GregTech;
import gregtech.tool.electric.ElectricToolItem;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Tools make their sound when they are used in a crafting grid. Electric ones do so in {@code GTElectricTools}. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class CraftingSounds {
    /** Setting: TOOL_SOUNDS */
    static final boolean TOOL_SOUNDS = true;

    private CraftingSounds() {}

    @SubscribeEvent
    static void play(PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        if (!TOOL_SOUNDS || player.level().isClientSide) return;
        for (int slot = 0; slot < event.getInventory().getContainerSize(); slot++) {
            ItemStack stack = event.getInventory().getItem(slot);
            if (!(stack.getItem() instanceof MaterialToolItem tool) || tool instanceof ElectricToolItem) continue;
            SoundEvent sound = tool.properties().sounds().crafting().get();
            float pitch = 0.9F + player.getRandom().nextFloat() * 0.2F;
            if (sound != SoundEvents.EMPTY) player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1, pitch);
        }
    }
}
