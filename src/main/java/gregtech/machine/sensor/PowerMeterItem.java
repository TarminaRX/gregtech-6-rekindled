package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.energy.EnergyType;
import gregtech.machine.rotation.GearboxBlockEntity;
import gregtech.tool.ToolTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** Tells how much power goes through a wire or an axle. It never wears. */
public final class PowerMeterItem extends Item {
    private final EnergyType energyType;

    /** @param energyType electricity or rotation */
    public PowerMeterItem(EnergyType energyType) {
        super(new Properties());
        this.energyType = energyType;
    }

    /** Goes before the block's own reaction, which would use up the click. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack meter, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide || context.getPlayer() == null) return InteractionResult.PASS;
        SensorTarget target = SensorTarget.of(level, context.getClickedPos(), context.getClickedFace());
        // It has to touch the wire itself.
        if (!target.pos().equals(context.getClickedPos())) return InteractionResult.PASS;
        Gauge power = energyType == EnergyType.ROTATION ? PowerReadings.rotation(target) : PowerReadings.electricity(target);
        if (power.maximum() <= 0) return InteractionResult.PASS;
        // A gearbox also tells which of its sides take and which give.
        if (energyType == EnergyType.ROTATION && target.block() instanceof GearboxBlockEntity gearbox) {
            for (Direction side : Direction.values()) {
                if (!gearbox.process().reaches(side.get3DDataValue())) continue;
                ToolTarget.tell(context, gearbox.process().wasTurnedFrom(side.get3DDataValue()) ? "gearbox.accepts_from" : "gearbox.emits_to",
                        Component.translatable("message.gregtech.side." + side.getSerializedName()));
            }
        }
        ToolTarget.tell(context, "power_per_tick", power.value(), energyType.unit());
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }
}
