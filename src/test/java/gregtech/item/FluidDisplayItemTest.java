package gregtech.item;

import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class FluidDisplayItemTest {
    private static final FluidStack LAVA = new FluidStack(Fluids.LAVA, 4000);

    @Test
    void remembersItsFluidWhenSaved(MinecraftServer server) {
        ItemStack display = FluidDisplayItem.of(LAVA);
        ItemStack loaded = ItemStack.parseOptional(server.registryAccess(),
                (CompoundTag) display.save(server.registryAccess()));
        assertTrue(FluidStack.matches(LAVA, FluidDisplayItem.fluidIn(loaded)));
        assertEquals(LAVA.getHoverName(), loaded.getHoverName());
    }

    @Test
    void describesItsFluid(MinecraftServer server) {
        List<Component> tooltip = new ArrayList<>();
        ItemStack display = FluidDisplayItem.of(LAVA);
        display.getItem().appendHoverText(display, Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        // As the original: amount, worth, temperature, state, density, light, viscosity, simplicity, fuel and owner.
        assertEquals(10, tooltip.size());
        assertEquals("Amount: 4000 L", tooltip.getFirst().getString());
        assertTrue(tooltip.toString().contains("1300"));
    }

    @Test
    void cannotBeDrained(MinecraftServer server) {
        assertTrue(FluidUtil.getFluidContained(FluidDisplayItem.of(LAVA)).isEmpty());
    }

    @Test
    void standsInOnlyForRecipesWithoutItems(MinecraftServer server) {
        List<ItemStack> input = List.of(new ItemStack(Items.COBBLESTONE));
        ItemStack icon = new MachineRecipe(input, List.of(), List.of(LAVA), 16, 16).icon();
        assertTrue(ItemStack.matches(FluidDisplayItem.of(LAVA), icon));
        ItemStack stone = new ItemStack(Items.STONE);
        assertTrue(ItemStack.matches(stone, new MachineRecipe(input, List.of(RecipeOutput.certain(stone)), List.of(LAVA), 16, 16).icon()));
    }
}
