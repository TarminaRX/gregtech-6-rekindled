package gregtech.recipe;

import gregtech.block.RockBlock;
import gregtech.block.RockShape;
import gregtech.block.RockSlabBlock;
import gregtech.block.RockTypes;
import gregtech.block.RockType;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTRocks;
import gregtech.registry.GTStoneGenerators;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Optional;

/** Smashes the shapes of this mod's rocks with a hammer: walls crack, cracked ones fall apart into loose rocks. */
final class RockSmashing implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;
    private static final int LOOSE_ROCKS = 4;
    /** Chances of each loose rock to stay in one piece. */
    private static final int FROM_COBBLESTONE = 8000;
    private static final int FROM_BRICKS = 7000;

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack input = inputs.getFirst();
        if (Block.byItem(input.getItem()) instanceof RockBlock block && !(block instanceof RockSlabBlock)) {
            return Optional.of(recipe(RecipeInput.used(input.copyWithCount(1)), smashed(block.rock(), block.shape())));
        }
        return generated(input).map(stone -> recipe(RecipeInput.kept(input), RecipeOutput.certain(stone)));
    }

    private static MachineRecipe recipe(RecipeInput input, RecipeOutput output) {
        return new MachineRecipe(List.of(input), List.of(output), List.of(), List.of(), ENERGY_PER_TICK, DURATION);
    }

    private static RecipeOutput smashed(RockType rock, RockShape shape) {
        return switch (shape) {
            case STONE, CHISELED, SMOOTH -> RecipeOutput.certain(block(rock, RockShape.COBBLESTONE));
            case COBBLESTONE, MOSSY_COBBLESTONE -> new RecipeOutput(looseRocks(rock), FROM_COBBLESTONE);
            case CRACKED_BRICKS, MOSSY_BRICKS, REINFORCED_BRICKS, REDSTONE_BRICKS -> new RecipeOutput(looseRocks(rock), FROM_BRICKS);
            default -> RecipeOutput.certain(block(rock, RockShape.CRACKED_BRICKS));
        };
    }

    /** What a module gives. The one for blackstone makes basalt, too, because blackstone was in other mods. */
    private static Optional<ItemStack> generated(ItemStack module) {
        if (module.is(GTStoneGenerators.STONE)) return Optional.of(new ItemStack(Items.COBBLESTONE));
        boolean isBasalt = module.is(GTStoneGenerators.BASALT) || module.is(GTStoneGenerators.BLACKSTONE);
        return isBasalt ? Optional.of(block(RockTypes.get("Basalt"), RockShape.COBBLESTONE)) : Optional.empty();
    }

    private static ItemStack block(RockType rock, RockShape shape) {
        return GTRocks.rocks().get(rock).get(shape).toStack();
    }

    private static ItemStack looseRocks(RockType rock) {
        return MaterialItemLookup.stack("rockGt", MaterialCatalog.get().material(rock.material()), LOOSE_ROCKS);
    }
}
