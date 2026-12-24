package gregtech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.WeightedListInt;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/** A block of a {@link RockOreType}. Fire can destroy some of them, but does not spread from them. */
public class RockOreBlock extends DropExperienceBlock {
    private static final float STONE_HARDNESS = 1.5F;
    private static final float STONE_RESISTANCE = 6;
    /** One point in one of eight cases. */
    private static final IntProvider EXPERIENCE = new WeightedListInt(SimpleWeightedRandomList.<IntProvider>builder()
            .add(ConstantInt.of(0), 7).add(ConstantInt.of(1), 1).build());

    private final int flammability;

    public RockOreBlock(RockOreType type) {
        super(EXPERIENCE, BlockBehaviour.Properties.of()
                .strength(STONE_HARDNESS * type.hardness(), STONE_RESISTANCE)
                .sound(SoundType.STONE)
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops());
        flammability = type.flammability();
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return flammability;
    }
}
