package gregtech.item;

import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.fluid.FluidDefinition;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTFluids;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Every fluid that is not hidden, as a bucket on a fluid display, in the original's order. The original listed them in
 * its recipe viewer. In creative mode a click puts them into tanks.
 */
public final class FluidDisplayTab {
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    public static final String TITLE = "itemGroup.gregtech.fluids";

    static {
        TABS.register("fluids", () -> CreativeModeTab.builder()
                .title(Component.translatableWithFallback(TITLE, "Fluids"))
                .icon(() -> FluidDisplayItem.of(new FluidStack(GTFluids.get("water"), FluidDisplayItem.BUCKET)))
                .displayItems((parameters, output) -> stacks().forEach(output::accept))
                .build());
    }

    private FluidDisplayTab() {}

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }

    static List<ItemStack> stacks() {
        return ReferenceDataLoader.read("fluids.json", new TypeToken<List<FluidDefinition>>() {}).stream().filter(definition -> !definition.is("HIDDEN"))
                .map(FluidDefinition::name).map(name -> FluidDisplayItem.of(new FluidStack(GTFluids.get(name), FluidDisplayItem.BUCKET))).toList();
    }
}
