package gregtech.tool;

import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.List;
import java.util.function.Consumer;

/** What tools get out of plants in addition to what they drop anyway: grass from grass, and sticks from dead bushes. */
final class PlantCutting {
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final int GRASS = 12_000;

    private PlantCutting() {}

    /** What a sword, knife or sense gets: grass, or else sticks. */
    static void cut(BlockState plant, RandomSource random, int fortune, List<ItemStack> drops) {
        if (plant.is(Blocks.SHORT_GRASS) || plant.is(Blocks.FERN)) {
            addGrass(1 + random.nextInt(1 + fortune), drops::add);
        } else if (plant.is(Blocks.TALL_GRASS) || plant.is(Blocks.LARGE_FERN)) {
            // Both halves drop something, but it is one plant.
            if (plant.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER) addGrass(2 + random.nextInt(1 + fortune) + random.nextInt(1 + fortune), drops::add);
        } else {
            sticks(plant, random, fortune, drops);
        }
    }

    /** What an axe gets out of a dead bush. */
    static void sticks(BlockState plant, RandomSource random, int fortune, List<ItemStack> drops) {
        if (plant.is(Blocks.DEAD_BUSH)) drops.add(MaterialItemLookup.stack("stick", MaterialCatalog.get().material("WoodDead"), 1 + random.nextInt(2 + fortune)));
    }

    private static void addGrass(int count, Consumer<ItemStack> drops) {
        for (Item grass : OldItems.find(FOOD, GRASS)) drops.accept(new ItemStack(grass, count));
    }
}
