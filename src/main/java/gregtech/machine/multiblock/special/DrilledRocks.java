package gregtech.machine.multiblock.special;

import gregtech.block.OreBlockType;
import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.block.RockShape;
import gregtech.block.RockType;
import gregtech.block.RockTypes;
import gregtech.material.Material;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTRocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The kinds of rock that a bedrock drill digs out, by their numbers.
 *
 * <p>Those of this mod come first, in the original's order. Behind them are the stone and the deepslate of Minecraft, which
 * the original took from another mod. Where one is missing, an even number gives deepslate and an odd one stone.
 */
final class DrilledRocks {
    private static final List<String> OWN = List.of("GraniteBlack", "GraniteRed", "Basalt", "Marble", "Limestone", "Granite", "Diorite",
            "Andesite", "Komatiite", "Greenschist", "Blueschist", "Kimberlite", "Quartzite", "Prismarine", "PrismarineDark", "Slate", "Shale");
    static final int COUNT = OWN.size() + 2;

    private static final String NETHERRACK = "netherrack";
    private static final String DEEPSLATE = "deepslate";
    private static final String STONE = "stone";

    private DrilledRocks() {}

    private static Optional<RockType> own(int number) {
        return number >= OWN.size() ? Optional.empty()
                : RockTypes.withPrismarine().stream().filter(rock -> rock.material().equals(OWN.get(number))).findFirst();
    }

    private static boolean isDeepslate(int number) {
        return number % 2 == 0;
    }

    static ItemStack rock(int number, boolean isNether) {
        if (isNether) return new ItemStack(Blocks.NETHERRACK);
        return own(number).map(rock -> GTRocks.rocks().get(rock).get(RockShape.COBBLESTONE).toStack())
                .orElseGet(() -> new ItemStack(isDeepslate(number) ? Blocks.COBBLED_DEEPSLATE : Blocks.COBBLESTONE));
    }

    /** The rubble of an ore, or nothing if there is none of this material. */
    static ItemStack ore(Material material, int number, boolean isNether) {
        Stream<String> hosts = isNether ? Stream.of(NETHERRACK) : Stream.concat(own(number).map(RockType::path).stream(),
                isDeepslate(number) ? Stream.of(DEEPSLATE, STONE) : Stream.of(STONE));
        return hosts.flatMap(host -> rubble(host, material).stream()).findFirst().map(DeferredBlock::toStack).orElse(ItemStack.EMPTY);
    }

    private static Optional<DeferredBlock<Block>> rubble(String host, Material material) {
        for (OreBlockType type : OreBlockTypes.all()) {
            if (type.kind() != OreKind.BROKEN || !type.host().equals(host)) continue;
            Map<Material, DeferredBlock<Block>> blocks = GTOreBlocks.all().get(type);
            return Optional.ofNullable(blocks.get(material));
        }
        return Optional.empty();
    }
}
