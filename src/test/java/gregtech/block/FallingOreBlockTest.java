package gregtech.block;

import gregtech.GregTech;
import gregtech.TestLevels;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class FallingOreBlockTest {

    /** The original's {@code PrefixBlockFallingEntity} deals 2 damage per block fallen, up to 40. */
    @Test
    void hurtsWhoeverItLandsOn(MinecraftServer server) {
        FallingBlockEntity entity = new FallingBlockEntity(EntityType.FALLING_BLOCK, TestLevels.overworld(server));
        FallingOreBlock ore = (FallingOreBlock) BuiltInRegistries.BLOCK.get(GregTech.id("ore/gravel/iron"));
        ore.falling(entity);

        CompoundTag saved = entity.saveWithoutId(new CompoundTag());
        assertTrue(saved.getBoolean("HurtEntities"));
        assertEquals(2, saved.getFloat("FallHurtAmount"));
        assertEquals(40, saved.getInt("FallHurtMax"));
    }
}
