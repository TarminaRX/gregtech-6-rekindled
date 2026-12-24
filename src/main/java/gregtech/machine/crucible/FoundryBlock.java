package gregtech.machine.crucible;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.tool.ToolTarget;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** What crucibles and molds have in common: they look like their material, which also decides how much heat they stand. */
public abstract class FoundryBlock extends BaseEntityBlock implements ToolTarget {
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

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected final MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Crucibles and molds are only created from the exported data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
