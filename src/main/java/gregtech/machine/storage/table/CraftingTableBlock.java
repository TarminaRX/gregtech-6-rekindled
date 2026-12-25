package gregtech.machine.storage.table;

import gregtech.energy.ElectricPort;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.ContainerBlock;
import gregtech.registry.GTStorage;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A crafting table that keeps what lies on it, uses what is in it and in the drawers next to it, and draws blueprints. The
 * grid is on top, and there is a drawer in front that also opens from behind.
 */
public class CraftingTableBlock extends ContainerBlock implements ToolTarget {
    /** What vanilla gives for the first crafting table. */
    private static final ResourceLocation FIRST_TABLE = ResourceLocation.withDefaultNamespace("story/root");

    /** Charges the tools on it with any kind of energy. */
    public static final class Charging extends CraftingTableBlock implements ElectricPort {
        public Charging(MachineDefinition definition) {
            super(definition);
        }

        @Override
        public boolean hasTerminal(BlockState state, Direction side) {
            return true;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CraftingTableBlockEntity.Charging(pos, state);
        }
    }

    public CraftingTableBlock(MachineDefinition definition) {
        super(definition);
    }

    private static boolean isDrawer(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return side != Direction.UP && !isDrawer(state, side);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CraftingTableBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return type == GTStorage.CRAFTING_TABLE_ENTITY.get() || type == GTStorage.CHARGING_CRAFTING_TABLE_ENTITY.get()
                ? (tickLevel, pos, tickState, table) -> ((CraftingTableBlockEntity) table).tick() : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean isTop = hit.getDirection() == Direction.UP;
        if (!isTop && !isDrawer(state, hit.getDirection())) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && level.getBlockEntity(pos) instanceof CraftingTableBlockEntity table) {
            AdvancementHolder advancement = visitor.server.getAdvancements().get(FIRST_TABLE);
            if (advancement != null) advancement.value().criteria().keySet().forEach(step -> visitor.getAdvancements().award(advancement, step));
            if (isTop) table.openGrid(visitor);
            else table.openDrawer(visitor);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CraftingTableBlockEntity table)) return 0;
        boolean isTop = context.getClickedFace() == Direction.UP;
        String part = isTop ? "top" : "drawer";
        if (tool == ToolTypes.MONKEY_WRENCH) {
            ToolTarget.tell(context, "table.access." + part + (table.toggleAccess(isTop) ? ".on" : ".off"));
        } else if (tool == ToolTypes.SCREWDRIVER) {
            ToolTarget.tell(context, "table.filter." + part + (table.toggleFilter(isTop) ? ".on" : ".off"));
        } else {
            return 0;
        }
        return Hammerable.NORMAL_EFFORT;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(toolTooltip("monkey_wrench"));
        lines.add(toolTooltip("screwdriver"));
        super.appendHoverText(stack, context, lines, flag);
        lines.add(toolTooltip("facing"));
    }
}
