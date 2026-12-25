package gregtech.recipe;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.item.Blueprint;
import gregtech.item.CanvasPicture;
import gregtech.item.UsbData;
import gregtech.machine.computer.UsbDrive;
import gregtech.machine.computer.UsbItems;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Says what is on USB sticks and hard drives. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class UsbTooltips {
    private static final String REPLICABLE = "PROCESSING.UUM_SYNTHESISABLE";
    private static final long ENERGY_PER_PARTICLE = 65_536;

    private UsbTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        HolderLookup.Provider registries = event.getContext().registries();
        if (UsbItems.STICK.includes(stack, 0)) {
            UsbData.of(stack).ifPresent(data -> {
                describe(data, registries, event.getToolTip(), true);
                event.getToolTip().add(text("tier", ChatFormatting.DARK_GRAY, data.tier()));
            });
        } else if (UsbItems.HARD_DRIVE.includes(stack, 0)) {
            describe(UsbDrive.of(stack), registries, event.getToolTip());
        }
    }

    static void describe(UsbDrive drive, @Nullable HolderLookup.Provider registries, List<Component> lines) {
        if (drive.files().isEmpty()) {
            lines.add(text("formatted", ChatFormatting.AQUA));
            return;
        }
        for (int place = 0; place < UsbDrive.PLACES; place++) {
            UsbData data = drive.files().get(place);
            if (data == null) lines.add(text("empty_place", ChatFormatting.DARK_GRAY, place));
            else describe(data, registries, lines, false);
        }
    }

    /** @param registries null if there is no world yet. Then nobody can read items */
    static void describe(UsbData data, @Nullable HolderLookup.Provider registries, List<Component> lines, boolean inDetail) {
        CompoundTag content = data.content();
        switch (data.kind()) {
            case UsbData.CANVAS -> CanvasPicture.read(content).map(BlockState::getBlock).ifPresent(block -> lines.add(text("canvas", ChatFormatting.AQUA, block.getName())));
            case UsbData.MATERIAL -> {
                String name = content.getString(MolecularScannerRecipes.MATERIAL);
                MaterialCatalog.get().materials().stream().filter(material -> material.name().equals(name)).findFirst()
                        .ifPresent(material -> describe(material, lines, inDetail));
            }
            case UsbData.MAP -> lines.add(text("map", ChatFormatting.AQUA, content.getInt(VisualScannerSource.MAP_ID)));
            case UsbData.BOOK -> bookIn(content, registries).ifPresent(book -> {
                lines.add(text("book", ChatFormatting.AQUA, book.title().raw()));
                if (inDetail && !book.author().isEmpty()) lines.add(text("author", ChatFormatting.AQUA, book.author()));
            });
            case UsbData.BLUEPRINT -> {
                ItemStack made = registries == null ? ItemStack.EMPTY : Blueprint.read(registries, content).map(Blueprint::result).orElse(ItemStack.EMPTY);
                if (made.isEmpty()) lines.add(text("blueprint.random", ChatFormatting.AQUA));
                else lines.add(text(inDetail ? "blueprint" : "blueprint.short", ChatFormatting.AQUA, made.getHoverName()));
            }
            default -> {}
        }
    }

    private static Optional<WrittenBookContent> bookIn(CompoundTag content, @Nullable HolderLookup.Provider registries) {
        if (registries == null) return Optional.empty();
        DataComponentPatch components = DataComponentPatch.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE),
                content.get(VisualScannerSource.COMPONENTS)).result().orElse(DataComponentPatch.EMPTY);
        Optional<? extends WrittenBookContent> book = components.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return book == null ? Optional.empty() : book.map(found -> found);
    }

    private static void describe(Material material, List<Component> lines, boolean inDetail) {
        Component name = Component.literal(material.displayName()).withStyle(ChatFormatting.WHITE);
        if (!material.hasTag(REPLICABLE)) {
            lines.add(text("material.unusable", ChatFormatting.AQUA, name));
            return;
        }
        long energy = (material.neutrons() + material.protons()) * ENERGY_PER_PARTICLE;
        if (!inDetail) {
            lines.add(text("material.short", ChatFormatting.AQUA, name, material.neutrons(), material.protons(), energy));
            return;
        }
        String anti = material.hasTag(MaterialTags.ANTIMATTER) ? "_anti" : "";
        lines.add(text("material", ChatFormatting.AQUA, name));
        lines.add(text("material.replicable", ChatFormatting.AQUA));
        lines.add(text("material.neutral" + anti, ChatFormatting.WHITE, material.neutrons()));
        lines.add(text("material.charged" + anti, ChatFormatting.WHITE, material.protons()));
        lines.add(text("material.energy", ChatFormatting.WHITE, energy, EnergyType.QUANTUM.unit()));
    }

    private static MutableComponent text(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.usb." + key, values).withStyle(color);
    }
}
