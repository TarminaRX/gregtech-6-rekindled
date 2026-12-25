package gregtech.item.gadget;

import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.rotation.GearboxBlockEntity;
import gregtech.registry.GTGadgets;
import gregtech.tool.ToolTarget;
import gregtech.wire.WireBlockEntity;
import gregtech.wire.laser.LaserWireBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;

/** Tells how much energy went through a block in the last tick. It never wears. */
public final class MeterItem extends Item {
    /** What it can read, and the unit of that. */
    public enum Kind {
        ELECTRICITY("EU/t", block -> block instanceof WireBlockEntity wire ? OptionalLong.of(wire.powerLastTick())
                : block instanceof LaserWireBlockEntity laser ? OptionalLong.of(laser.powerLastTick()) : OptionalLong.empty()),
        ROTATION("RU/t", block -> block instanceof AxleBlockEntity axle ? OptionalLong.of(axle.energyLastTick())
                : block instanceof GearboxBlockEntity gearbox ? OptionalLong.of(gearbox.process().energyLastTick()) : OptionalLong.empty());

        private final String unit;
        private final Function<BlockEntity, OptionalLong> reading;

        Kind(String unit, Function<BlockEntity, OptionalLong> reading) {
            this.unit = unit;
            this.reading = reading;
        }
    }

    private final Kind kind;

    public MeterItem(Kind kind) {
        super(new Properties());
        this.kind = kind;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack meter, UseOnContext context) {
        if (context.getLevel().isClientSide || context.getPlayer() == null) return InteractionResult.PASS;
        OptionalLong energy = kind.reading.apply(context.getLevel().getBlockEntity(context.getClickedPos()));
        if (energy.isEmpty()) return InteractionResult.PASS;
        ToolTarget.tell(context, Component.literal(energy.getAsLong() + " " + kind.unit));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack meter, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GTGadgets.addDescription(this, lines);
    }
}
