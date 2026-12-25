package gregtech.client;

import gregtech.GregTech;
import gregtech.block.building.OwnedFoamBlock;
import gregtech.machine.crucible.CrucibleBlock;
import gregtech.machine.electric.PowerCellBlock;
import gregtech.machine.electric.PowerCellItem;
import gregtech.mixin.BlockColorsAccessor;
import gregtech.mixin.ItemColorsAccessor;
import gregtech.paint.Paint;
import gregtech.paint.Paintables;
import gregtech.paint.Painting;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTPaint;
import gregtech.registry.GTRedstoneWires;
import gregtech.registry.GTWires;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Shows paint. It goes over the colours that all others have registered: whatever is painted has the colour of the paint
 * instead of that of its material, and everything else is asked as before.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
final class PaintRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int NO_TINT = -1;
    private static final int MATERIAL_LAYER = 0;
    /** Paint on a cable covers the insulation and not the metal in it. */
    private static final int INSULATION_LAYER = 1;

    private PaintRendering() {}

    /** Late enough for all colours to be there. */
    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            coverBlocks(Minecraft.getInstance().getBlockColors());
            coverItems(Minecraft.getInstance().getItemColors());
            GTPaint.cans().values().forEach(can -> ItemProperties.register(can.get(), GregTech.id("used"),
                    (stack, level, holder, seed) -> stack.has(GTBuildingBlocks.SPRAY_LEFT) ? 1 : 0));
        });
    }

    @SuppressWarnings("deprecation")
    static void coverBlocks(BlockColors colors) {
        Set<Block> insulated = insulated();
        Map<Block, BlockColor> all = ((BlockColorsAccessor) colors).gregtech$all();
        for (Block block : Paintables.all()) {
            BlockColor before = all.get(block);
            int painted = insulated.contains(block) ? INSULATION_LAYER : MATERIAL_LAYER;
            colors.register((state, level, pos, layer) -> {
                Integer color = layer == painted && level != null && pos != null && !isOrdinary(Painting.at(level, pos), block)
                        ? Painting.colorAt(level, pos, state) : null;
                if (color != null) return OPAQUE | changed(state, color);
                return before == null ? NO_TINT : before.getColor(state, level, pos, layer);
            }, block);
        }
    }

    @SuppressWarnings("deprecation")
    static void coverItems(ItemColors colors) {
        Set<Block> insulated = insulated();
        Map<Item, ItemColor> all = ((ItemColorsAccessor) colors).gregtech$all();
        for (Block block : Paintables.all()) {
            ItemColor before = all.get(block.asItem());
            int painted = insulated.contains(block) ? INSULATION_LAYER : MATERIAL_LAYER;
            colors.register((stack, layer) -> {
                Integer color = layer == painted && !isOrdinary(stack.get(GTPaint.PAINT_ON_ITEM), block) ? Painting.colorOf(stack) : null;
                if (color != null) return OPAQUE | (stack.getItem() instanceof PowerCellItem cell && cell.charge(stack) == 0 ? dark(color) : color);
                return before == null ? NO_TINT : before.getColor(stack, layer);
            }, block);
        }
    }

    /** Whether a pipe in foam without a colour looks like the pipe always does. Foam that is a block has no other colour. */
    private static boolean isOrdinary(@Nullable Paint paint, Block block) {
        return paint != null && paint.isBare() && !(block instanceof OwnedFoamBlock);
    }

    private static Set<Block> insulated() {
        Set<Block> insulated = Collections.newSetFromMap(new IdentityHashMap<>());
        GTWires.wires().filter(wire -> wire.get().type().insulated()).forEach(wire -> insulated.add(wire.get()));
        GTRedstoneWires.wires().forEach(wire -> {
            if (wire.get().type().insulated()) insulated.add(wire.get());
        });
        return insulated;
    }

    /** What blocks do to the colour of their material, they do to paint as well. */
    private static int changed(BlockState state, int color) {
        if (state.getBlock() instanceof CrucibleBlock && state.getValue(CrucibleBlock.OVERHEATING)) return CrucibleRendering.glowing(color);
        return state.getBlock() instanceof PowerCellBlock && state.getValue(PowerCellBlock.CHARGE) == 0 ? dark(color) : color;
    }

    private static int dark(int color) {
        return color >> 1 & 0x7F7F7F;
    }

    // For blocks that draw themselves

    /** @param material the colour that it has without paint */
    static int colorOf(BlockEntity block, int material) {
        Paint paint = Painting.of(block);
        return paint == null ? material : paint.color();
    }

    static int colorOf(ItemStack stack, int material) {
        Paint paint = stack.get(GTPaint.PAINT_ON_ITEM);
        return paint == null ? material : paint.color();
    }
}
