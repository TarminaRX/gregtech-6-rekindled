package gregtech.config;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** SmallerVanillaToolDurability: on by default, as in the original. Off, the event changes nothing, which the list shows. */
@ExtendWith(EphemeralTestServerProvider.class)
class VanillaToolDurabilityTest {
    @Test
    void vanillaToolsWearOutSooner(MinecraftServer server) {
        assertEquals(8, new ItemStack(Items.WOODEN_PICKAXE).getMaxDamage());
        assertEquals(512, new ItemStack(Items.DIAMOND_SWORD).getMaxDamage());
        assertEquals(2031, new ItemStack(Items.NETHERITE_PICKAXE).getMaxDamage());
        assertEquals(25, VanillaToolDurability.durabilities().size());
        try (Setting.Restore off = GTConfig.Startup.SMALLER_VANILLA_TOOL_DURABILITY.set(false)) {
            assertEquals(0, VanillaToolDurability.durabilities().size());
        }
    }
}
