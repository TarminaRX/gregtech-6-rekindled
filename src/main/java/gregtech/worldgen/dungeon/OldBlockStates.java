package gregtech.worldgen.dungeon;

import gregtech.registry.GTRocks;
import gregtech.registry.OldItems;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

import javax.annotation.Nullable;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;
import java.util.Map;

/**
 * The block of today for a block of 1.7.10 by its name and damage value, with the state that the damage value meant. Blocks of
 * this mod come from {@link OldItems}, and those of vanilla whose damage value says which way they face or how far they have
 * grown are worked out here.
 */
final class OldBlockStates {
    /** 1.7.10's order of the four directions in the damage values of beds, doors, cocoa and the like. */
    private static final Direction[] HORIZONTAL = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
    /** Damage values of torches and buttons on walls: 1 east, 2 west, 3 south, 4 north. */
    private static final Direction[] ON_WALL = {Direction.UP, Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH, Direction.UP};
    private static final Block[] LOGS = {Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG, Blocks.JUNGLE_LOG};
    private static final Block[] DOUBLE_PLANTS = {Blocks.SUNFLOWER, Blocks.LILAC, Blocks.TALL_GRASS, Blocks.LARGE_FERN, Blocks.ROSE_BUSH, Blocks.PEONY};
    private static final Map<String, IntFunction<BlockState>> VANILLA = Map.ofEntries(
            Map.entry("minecraft:air", meta -> Blocks.AIR.defaultBlockState()),
            Map.entry("minecraft:water", meta -> Blocks.WATER.defaultBlockState()),
            Map.entry("minecraft:flowing_water", meta -> Blocks.WATER.defaultBlockState()),
            Map.entry("minecraft:lit_redstone_lamp", meta -> Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true)),
            Map.entry("minecraft:nether_wart_block", meta -> Blocks.NETHER_WART_BLOCK.defaultBlockState()),
            Map.entry("minecraft:melon_block", meta -> Blocks.MELON.defaultBlockState()),
            Map.entry("minecraft:pumpkin", meta -> Blocks.PUMPKIN.defaultBlockState()),
            Map.entry("minecraft:reeds", meta -> Blocks.SUGAR_CANE.defaultBlockState()),
            Map.entry("minecraft:sticky_piston", meta -> Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.from3DDataValue(meta & 7))),
            Map.entry("minecraft:redstone_torch", meta -> (meta >= 1 && meta <= 4
                    ? Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, ON_WALL[meta])
                    : Blocks.REDSTONE_TORCH.defaultBlockState()).setValue(RedstoneTorchBlock.LIT, true)),
            Map.entry("minecraft:stone_button", meta -> Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, (meta & 7) >= 1 && (meta & 7) <= 4 ? AttachFace.WALL : AttachFace.FLOOR)
                    .setValue(ButtonBlock.FACING, (meta & 7) >= 1 && (meta & 7) <= 4 ? ON_WALL[meta & 7] : Direction.NORTH)),
            Map.entry("minecraft:iron_door", meta -> (meta & 8) == 0
                    ? Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, door(meta & 3)).setValue(DoorBlock.OPEN, (meta & 4) != 0)
                    : Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
                            .setValue(DoorBlock.HINGE, (meta & 1) != 0 ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT)),
            Map.entry("minecraft:bed", meta -> Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, HORIZONTAL[meta & 3])
                    .setValue(BedBlock.PART, (meta & 8) != 0 ? BedPart.HEAD : BedPart.FOOT)),
            Map.entry("minecraft:anvil", meta -> new Block[] {Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.DAMAGED_ANVIL}[Math.min(2, meta >> 2)].defaultBlockState()
                    .setValue(AnvilBlock.FACING, HORIZONTAL[meta & 3].getClockWise())),
            Map.entry("minecraft:cauldron", meta -> (meta & 3) == 0 ? Blocks.CAULDRON.defaultBlockState()
                    : Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, meta & 3)),
            Map.entry("minecraft:cocoa", meta -> Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, HORIZONTAL[meta & 3])
                    .setValue(CocoaBlock.AGE, Math.min(2, meta >> 2 & 3))),
            Map.entry("minecraft:farmland", meta -> Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, Math.min(7, meta))),
            Map.entry("minecraft:carrots", meta -> Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, meta & 7)),
            Map.entry("minecraft:potatoes", meta -> Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, meta & 7)),
            Map.entry("minecraft:wheat", meta -> Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, meta & 7)),
            Map.entry("minecraft:beetroots", meta -> Blocks.BEETROOTS.defaultBlockState().setValue(BlockStateProperties.AGE_3, Math.min(3, meta & 7))),
            Map.entry("minecraft:melon_stem", meta -> Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE, meta & 7)),
            Map.entry("minecraft:pumpkin_stem", meta -> Blocks.PUMPKIN_STEM.defaultBlockState().setValue(StemBlock.AGE, meta & 7)),
            Map.entry("minecraft:nether_wart", meta -> Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, Math.min(3, meta))),
            Map.entry("minecraft:end_portal_frame", meta -> Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(EndPortalFrameBlock.FACING, HORIZONTAL[meta & 3])
                    .setValue(EndPortalFrameBlock.HAS_EYE, (meta & 4) != 0)),
            Map.entry("minecraft:log", meta -> LOGS[meta & 3].defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z, Direction.Axis.Y}[meta >> 2 & 3])),
            Map.entry("minecraft:double_plant", meta -> (meta & 8) != 0 ? Blocks.SUNFLOWER.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER)
                    : DOUBLE_PLANTS[Math.min(5, meta & 7)].defaultBlockState()),
            Map.entry("minecraft:wooden_slab", meta -> withHalf(fromItems("minecraft:wooden_slab", meta & 7), (meta & 8) != 0)));
    /** Names that have been reported missing, so that each comes up once. */
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();

    private OldBlockStates() {}

    /** 1.7.10 doors: 0 faces east, 1 south, 2 west, 3 north. */
    private static Direction door(int direction) {
        return HORIZONTAL[(direction + 3) & 3];
    }

    /** @return null if this mod does not have it yet */
    static @Nullable BlockState of(String name, int meta) {
        IntFunction<BlockState> vanilla = VANILLA.get(name);
        if (vanilla != null) return vanilla.apply(meta);
        if (name.startsWith("minecraft:") && meta == 0 && !name.equals("minecraft:red_flower") && !name.equals("minecraft:sapling")
                && !name.equals("minecraft:planks") && !name.equals("minecraft:carpet")) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name));
            if (block != Blocks.AIR) return block.defaultBlockState();
        }
        var rock = GTRocks.findOriginal(name, meta);
        if (rock.isPresent()) return rock.get().get().defaultBlockState();
        int slab = name.lastIndexOf(".slab.");
        if (slab >= 0) {
            BlockState state = fromItems(name, meta);
            int side = Integer.parseInt(name.substring(slab + ".slab.".length()));
            if (state == null) return null;
            if (state.hasProperty(BlockStateProperties.FACING)) return state.setValue(BlockStateProperties.FACING, Direction.from3DDataValue(side));
            return withHalf(state, side == 1);
        }
        if (name.startsWith("gregtech:gt.block.bars.")) return bars(name, meta);
        return fromItems(name, meta);
    }

    private static @Nullable BlockState withHalf(@Nullable BlockState state, boolean isTop) {
        if (state == null || !state.hasProperty(SlabBlock.TYPE)) return state;
        return state.setValue(SlabBlock.TYPE, isTop ? SlabType.TOP : SlabType.BOTTOM);
    }

    /** Bars stand along the sides whose bits are set: 1 north, 2 south, 4 west, 8 east. */
    private static @Nullable BlockState bars(String name, int meta) {
        BlockState state = fromItems(name, 0);
        if (state == null) state = fromItems(name, OldItems.ANY_META);
        if (state == null) return null;
        Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
        for (int bit = 0; bit < 4; bit++) {
            var property = PipeBlock.PROPERTY_BY_DIRECTION.get(sides[bit]);
            if (state.hasProperty(property)) state = state.setValue(property, (meta & 1 << bit) != 0);
        }
        return state;
    }

    private static @Nullable BlockState fromItems(String name, int meta) {
        for (Item item : OldItems.find(name, meta)) if (item instanceof BlockItem block) return block.getBlock().defaultBlockState();
        if (MISSING.add(name + ":" + meta)) gregtech.GregTech.LOGGER.warn("Dungeons need the block {} with damage value {}, which does not exist yet", name, meta);
        return null;
    }
}
