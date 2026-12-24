package gregtech.integration.polymorph;

import com.illusivesoulworks.polymorph.api.client.PolymorphWidgets;
import com.illusivesoulworks.polymorph.api.client.base.PersistentRecipesWidget;
import gregtech.client.BasicMachineScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Adds Polymorph's button to the screens of basic machines. Never loaded on a dedicated server. */
public final class PolymorphClient {
    private PolymorphClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent event) -> PolymorphWidgets.getInstance().registerWidget(screen ->
                screen instanceof BasicMachineScreen machineScreen ? new MachineRecipesWidget(machineScreen) : null));
    }

    private static final class MachineRecipesWidget extends PersistentRecipesWidget {
        private final Slot outputSlot;

        MachineRecipesWidget(BasicMachineScreen screen) {
            super(screen);
            outputSlot = screen.getMenu().firstOutputSlot();
        }

        @Override
        public Slot getOutputSlot() {
            return outputSlot;
        }

        @Override
        public void selectRecipe(ResourceLocation option) {
            getSelectionWidget().getOutputWidgets().stream()
                    .filter(button -> button.getResourceLocation().equals(option))
                    .findFirst()
                    .ifPresent(button -> PacketDistributor.sendToServer(new ChooseRecipePayload(button.getOutput())));
        }
    }
}
