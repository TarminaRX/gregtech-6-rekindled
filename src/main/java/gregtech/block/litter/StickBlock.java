package gregtech.block.litter;

import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.worldgen.OldBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.List;
import java.util.Set;

/** A stick on the ground, of the wood that grows there or of some that has been lying for long. */
public final class StickBlock extends LitterBlock {
    private static final int BURNS_WELL = 300;
    private static final int OLD_WOOD_RARITY = 16;
    private static final List<String> OLD_WOODS = List.of("WoodDead", "WoodMossy", "WoodRotten");

    /**
     * @param biome  part of the name of a biome
     * @param isOnly whether all sticks there are of this wood, instead of most
     */
    private record Wood(String biome, String material, boolean isOnly) {}

    /** The first one that fits counts, because there are biomes such as ice deserts. */
    private static final List<Wood> WOODS = List.of(
            most("rainforest", "Wood"), most("firefly", "Wood"), most("dark forest", "Towerwood"), most("silver pine", "SilverPine"),
            most("redwood", "Redwood"), most("cypress", "Cypress"), most("maple", "Maple"), most("tropic", "Coconutwood"),
            most("aspen", "Aspen"), most("autumn", "Autumnwood"), most("spruce", "Spruce"), most("taiga", "Spruce"),
            most("boreal", "Spruce"), most("birch", "Birch"), most("jungle", "Junglewood"), most("savann", "Acacia"),
            most("roofed", "DarkOak"), most("dark oak", "DarkOak"), most("oak", "Oak"), all("alpine", "WoodFrozen"),
            most("pine", "Pine"), all("fire", "WoodScorched"), most("fir", "Fir"), all("volcan", "WoodScorched"),
            all("glacier", "WoodFrozen"), all("ice", "WoodFrozen"), all("cold", "WoodFrozen"), all("snow", "WoodFrozen"),
            all("frost", "WoodFrozen"), all("polar", "WoodFrozen"), all("swamp", "WoodMossy"), all("marsh", "WoodMossy"),
            all("moor", "WoodMossy"), all("mire", "WoodMossy"), all("bog", "WoodMossy"), all("mesa", "WoodDead"),
            all("desert", "WoodDead"), all("sahara", "WoodDead"), all("waste", "WoodDead"));

    public StickBlock(boolean placed) {
        super(placed, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).ignitedByLava());
    }

    private static Wood most(String biome, String material) {
        return new Wood(biome, material, false);
    }

    private static Wood all(String biome, String material) {
        return new Wood(biome, material, true);
    }

    @Override
    public LitterShape shapeAt(BlockPos pos) {
        return LitterShape.ofStick(pos);
    }

    @Override
    protected ItemStack pieces(LevelReader level, BlockPos pos, int count) {
        if (isPlaced() || level.isClientSide()) return new ItemStack(Items.STICK);
        return level.getBiome(pos).unwrapKey().map(OldBiomes::namesOf).map(names -> stick(names, RandomSource.create(), count))
                .orElseGet(() -> new ItemStack(Items.STICK, count));
    }

    /** @param biome the names that the biome had in the original */
    static ItemStack stick(Set<String> biome, RandomSource random, int count) {
        Wood wood = WOODS.stream().filter(candidate -> biome.stream().anyMatch(name -> name.contains(candidate.biome())))
                .findFirst().orElse(most("", "Wood"));
        int chance = wood.isOnly() ? OLD_WOODS.size() : random.nextInt(OLD_WOOD_RARITY);
        String material = chance < OLD_WOODS.size() ? OLD_WOODS.get(chance) : wood.material();
        return MaterialItemLookup.stack("stick", MaterialCatalog.get().material(material), count);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return BURNS_WELL;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return BURNS_WELL;
    }
}
