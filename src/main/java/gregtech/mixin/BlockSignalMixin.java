package gregtech.mixin;

import gregtech.cover.CoverAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets covers give redstone signals. Only blocks with a block entity can have any, so all others are not even looked at. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockSignalMixin {
    @Shadow
    public abstract boolean hasBlockEntity();

    /** The direction leads from whoever asks to the block, so the cover is on the other side. */
    @Inject(method = "getSignal", at = @At("RETURN"), cancellable = true)
    private void gregtech$askCover(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> signal) {
        if (hasBlockEntity()) signal.setReturnValue(CoverAccess.signal(level.getBlockEntity(pos), direction.getOpposite(), signal.getReturnValueI(), false));
    }

    @Inject(method = "getDirectSignal", at = @At("RETURN"), cancellable = true)
    private void gregtech$askCoverDirectly(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> signal) {
        if (hasBlockEntity()) signal.setReturnValue(CoverAccess.signal(level.getBlockEntity(pos), direction.getOpposite(), signal.getReturnValueI(), true));
    }
}
