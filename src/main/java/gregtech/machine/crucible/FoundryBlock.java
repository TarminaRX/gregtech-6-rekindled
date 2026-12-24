package gregtech.machine.crucible;

import gregtech.machine.MachineDefinition;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.tool.ToolTarget;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

/** What crucibles, molds and everything between them have in common: they look like their material, which also decides how much heat they stand. */
public abstract class FoundryBlock extends Block implements ToolTarget {
    private final MachineDefinition definition;
    private final Material material;
    private final int color;
    private final boolean acidProof;

    protected FoundryBlock(MachineDefinition definition, BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.STONE)
                .sound(SoundType.STONE)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .noOcclusion()
                // Pistons cannot move anything with a block entity.
                .pushReaction(PushReaction.BLOCK));
        this.definition = definition;
        this.material = MaterialCatalog.get().material(definition.parameters().getString("gt.material"));
        this.color = definition.parameters().getInt("gt.color");
        this.acidProof = definition.parameters().getBoolean("gt.acidproof");
    }

    public final MachineDefinition definition() {
        return definition;
    }

    public final Material material() {
        return material;
    }

    /** The colour of the material as RGB. */
    public final int color() {
        return color;
    }

    public final boolean isAcidProof() {
        return acidProof;
    }

    /** How hot it gets before it melts itself. */
    public final long maximumTemperature() {
        return CrucibleProcess.maximumTemperatureOf(material);
    }

    /** The ticker of a block entity that only does something on the server. */
    @SuppressWarnings("unchecked") // The types are the same, which the compiler cannot know.
    protected static <E extends BlockEntity, T extends BlockEntity> @Nullable BlockEntityTicker<T> serverTicker(
            Level level, BlockEntityType<T> actual, BlockEntityType<E> expected, BlockEntityTicker<? super E> ticker) {
        return !level.isClientSide && actual == expected ? (BlockEntityTicker<T>) ticker : null;
    }
}
