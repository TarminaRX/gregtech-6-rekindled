package gregtech.registry;

import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup.Content;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class GTCasingsTest {
    @Test
    void casingsAreMaterialItemsWithTheStackSizeOfTheirForm(MinecraftServer server) {
        assertEquals(4, GTCasings.all().size());
        GTCasings.all().forEach((form, casings) -> casings.forEach((material, casing) -> {
            ItemStack stack = casing.toStack();
            assertEquals(form.stackSize(), stack.getMaxStackSize());
            assertEquals(Optional.of(new Content(form, material)), MaterialItemLookup.contentOf(stack));
            assertEquals(Optional.of(stack.getItem()), MaterialItemLookup.find(form, material));
        }));
    }

    @Test
    void hardnessAndToolLevelFollowTheMaterial(MinecraftServer server) {
        BlockState steel = casing("casingMachineDouble", "Steel");
        // Steel has a quality of 2.
        assertEquals(2 * 3, steel.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
        assertEquals(6 * 3, steel.getExplosionResistance(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, null));
        assertTrue(steel.is(BlockTags.BEACON_BASE_BLOCKS));
        assertTrue(wrench("Steel").isCorrectToolForDrops(steel));
        assertFalse(wrench("Lead").isCorrectToolForDrops(steel));

        BlockState adamantium = casing("casingMachine", "Adamantium");
        assertFalse(wrench("Steel").isCorrectToolForDrops(adamantium));
        assertTrue(wrench("Adamantium").isCorrectToolForDrops(adamantium));
    }

    private static BlockState casing(String form, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return GTCasings.find(catalog.form(form), catalog.material(material)).orElseThrow().get().defaultBlockState();
    }

    private static ItemStack wrench(String material) {
        return GTTools.WRENCH.get().create(ToolMaterials.of(material, material));
    }
}
