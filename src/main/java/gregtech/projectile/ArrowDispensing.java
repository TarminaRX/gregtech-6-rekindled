package gregtech.projectile;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LevelEvent;

/** A dispenser shoots arrows of materials a little faster than a hand, and a little upwards. Arrows without a head only drop. */
final class ArrowDispensing extends DefaultDispenseItemBehavior {
    static final float SPEED = 1.10F;
    static final double LIFT = 0.1;
    /** Larger stacks stand for an endless supply, as in the original. */
    private static final int ENDLESS = 100;

    private final ProjectileForm form;

    ArrowDispensing(ProjectileForm form) {
        this.form = form;
    }

    @Override
    protected ItemStack execute(BlockSource source, ItemStack stack) {
        Level level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        Position position = DispenserBlock.getDispensePosition(source);
        MaterialArrow arrow = new MaterialArrow(level, position.x(), position.y(), position.z(), stack);
        arrow.shoot(facing.getStepX(), facing.getStepY() + LIFT, facing.getStepZ(), form.speed() * SPEED, form.precision());
        arrow.pickup = MaterialArrow.Pickup.ALLOWED;
        level.addFreshEntity(arrow);
        if (stack.getCount() < ENDLESS) stack.shrink(1);
        return stack;
    }

    @Override
    protected void playSound(BlockSource source) {
        source.level().levelEvent(LevelEvent.SOUND_DISPENSER_PROJECTILE_LAUNCH, source.pos(), 0);
    }
}
