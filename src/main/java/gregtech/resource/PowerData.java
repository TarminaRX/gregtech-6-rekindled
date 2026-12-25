package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.electric.ElectricEngineBlock;
import gregtech.machine.electric.ElectricEngineProcess;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTFluxMachines;
import gregtech.registry.GTPowerItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the drops and tags of flux machines and of everything that {@link GTPowerItems} registers. */
final class PowerData {
    private static final int WIRE_LEVEL = 3;

    private PowerData() {}

    /** Has to run after the other tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        Stream.concat(GTFluxMachines.machines(), GTPowerItems.machines()).forEach(block -> {
            addDrop(files, block.getId());
            ElectricData.addWrenchTags(tags, block);
        });
        GTFluxMachines.engines().forEach(engine -> ElectricData.addDrops(files, engine.getId(), ElectricData.ENGINE_DROPS.formatted(
                engine.getId(), ElectricEngineBlock.SETTING.getName(), ElectricEngineProcess.NORMAL_SETTING)));
        GTPowerItems.cells().forEach(cell -> {
            ElectricData.addDrops(files, cell.getId(), ElectricData.BATTERY_DROPS.formatted(cell.getId(), GTDataComponents.STORED_ENERGY.getId()));
            ElectricData.addToTag(tags, BlockTags.MINEABLE_WITH_PICKAXE.location(), cell.getId());
        });
        GTPowerItems.longDistanceWires().forEach(wire -> {
            addDrop(files, wire.block().getId());
            ElectricData.addToTag(tags, GregTech.id("mineable/wire_cutter"), wire.block().getId());
            ToolLevels.tagOf(WIRE_LEVEL).ifPresent(level -> ElectricData.addToTag(tags, level.location(), wire.block().getId()));
        });
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
        PowerCrafting.addTo(files);
    }

    private static void addDrop(Map<ResourceLocation, String> files, ResourceLocation block) {
        GeneratedPack.addJson(files, block.withPrefix("loot_table/blocks/"), CasingData.dropsItself(block));
    }
}
