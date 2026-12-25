package gregtech.block.building;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTBuildingBlocks;
import gregtech.resource.MaterialItemTags;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Concrete, asphalt, foam or glass in one colour. {@link ColoredSlabBlock} is half of one. */
public class ColoredBlock extends Block implements Foamable, ToolTarget {
    public static final String SPEED_TOOLTIP = "tooltip.gregtech.walk_speed";
    public static final String SPAWN_TOOLTIP = "tooltip.gregtech.spawn_proof";

    static final double FASTER = 1.3;
    private static final double FASTER_ABOVE_ICE = 1.05;
    private static final float SLIPPERY = 0.8F;
    private static final int LONGEST_DRYING = 5900;
    private static final int SHORTEST_DRYING = 100;
    private static final int LIGHT_BLOCKED_BY_SLAB = 3;
    private static final int LIGHT_BLOCKED = 15;
    private static final int GLOWING = 15;

    private final BuildingKind kind;
    private final DyeColor color;

    public ColoredBlock(BuildingKind kind, DyeColor color) {
        this(kind, color, false);
    }

    protected ColoredBlock(BuildingKind kind, DyeColor color, boolean isSlab) {
        super(propertiesOf(kind, color, isSlab));
        this.kind = kind;
        this.color = color;
    }

    private static Properties propertiesOf(BuildingKind kind, DyeColor color, boolean isSlab) {
        Properties properties = Properties.of().mapColor(color).strength(kind.hardness(isSlab), kind.resistance(isSlab))
                .sound(kind.isGlass() ? SoundType.GLASS : kind == BuildingKind.FRESH_FOAM ? SoundType.WOOL : SoundType.STONE)
                .isValidSpawn((state, level, pos, type) -> false);
        return switch (kind) {
            case FRESH_FOAM -> properties.noCollission().noLootTable().isRedstoneConductor((state, level, pos) -> !isSlab);
            case GLASS -> properties.noOcclusion();
            case GLOWING_GLASS -> properties.noOcclusion().lightLevel(state -> GLOWING);
            default -> properties.requiresCorrectToolForDrops();
        };
    }

    public final BuildingKind kind() {
        return kind;
    }

    public final DyeColor color() {
        return color;
    }

    /** The same thing of another kind, such as hard foam instead of fresh one. */
    protected BlockState turnInto(BlockState state, BuildingKind other) {
        return GTBuildingBlocks.block(other, color).get().defaultBlockState();
    }

    // Asphalt

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (kind == BuildingKind.ASPHALT) speedUp(entity, liesFlat(state) && isSlippery(level, pos.below()) ? FASTER_ABOVE_ICE : FASTER);
        super.stepOn(level, pos, state, entity);
    }

    /** Whether it is so thin that the block below is felt through it. */
    protected boolean liesFlat(BlockState state) {
        return false;
    }

    static boolean isSlippery(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock().getFriction() >= SLIPPERY;
    }

    static void speedUp(Entity entity, double factor) {
        Vec3 motion = entity.getDeltaMovement();
        if (!(entity instanceof LivingEntity) || motion.x == 0 && motion.z == 0 || entity.isInWater() || entity.isShiftKeyDown()) return;
        entity.setDeltaMovement(motion.multiply(factor, 1, factor));
    }

    // Foam

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (kind == BuildingKind.FRESH_FOAM && !level.isClientSide) {
            level.scheduleTick(pos, this, SHORTEST_DRYING + level.random.nextInt(LONGEST_DRYING));
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        dryFoam(level, pos, state);
    }

    @Override
    public boolean takesFoam() {
        return kind.isFoam();
    }

    @Override
    public boolean hasFoam(Level level, BlockPos pos, BlockState state) {
        return kind.isFoam();
    }

    @Override
    public boolean dryFoam(Level level, BlockPos pos, BlockState state) {
        return kind == BuildingKind.FRESH_FOAM && level.setBlock(pos, turnInto(state, BuildingKind.FOAM), UPDATE_ALL);
    }

    @Override
    public boolean removeFoam(Level level, BlockPos pos, BlockState state, Player player) {
        return kind.isFoam() && level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
    }

    // Concrete

    /** A drill makes holes for a rod of iron from the player's pockets. Slabs are too thin. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        Player player = context.getPlayer();
        if (kind != BuildingKind.CONCRETE || tool != ToolTypes.HAND_DRILL || player == null || !isWhole()) return 0;
        for (int slot = Inventory.INVENTORY_SIZE - 1; slot >= 0; slot--) {
            ItemStack rod = player.getInventory().getItem(slot);
            if (!rod.is(Rods.TAG)) continue;
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            if (!level.setBlock(pos, turnInto(level.getBlockState(pos), BuildingKind.REINFORCED_CONCRETE), UPDATE_ALL)) return 0;
            rod.consume(1, player);
            return Hammerable.NORMAL_EFFORT;
        }
        return 0;
    }

    /** Looked up late, because reading the materials takes a while. */
    private static final class Rods {
        private static final TagKey<Item> TAG = TagKey.create(Registries.ITEM,
                MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), "AnyIronOrSteel"));
    }

    protected boolean isWhole() {
        return true;
    }

    // Glass

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side) {
        if (!kind.isGlass() || !(neighbour.getBlock() instanceof ColoredBlock other) || other.kind != kind || other.color != color) {
            return super.skipRendering(state, neighbour, side);
        }
        Direction filled = filledSide(state);
        Direction filledThere = other.filledSide(neighbour);
        if (filled != null && side == filled.getOpposite()) return false;
        if (filledThere == null || filledThere == side.getOpposite()) return true;
        return filledThere == filled && side != filled;
    }

    /** The side that a slab lies against, or null for a whole block. */
    protected Direction filledSide(BlockState state) {
        return null;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return kind.isGlass() || super.propagatesSkylightDown(state, level, pos);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        if (kind.isGlass()) return 0;
        return isWhole() ? LIGHT_BLOCKED : LIGHT_BLOCKED_BY_SLAB;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (kind == BuildingKind.ASPHALT) lines.add(Component.translatable(SPEED_TOOLTIP).withStyle(ChatFormatting.AQUA));
        if (kind != BuildingKind.FRESH_FOAM) lines.add(Component.translatable(SPAWN_TOOLTIP).withStyle(ChatFormatting.AQUA));
    }
}
