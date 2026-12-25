package gregtech.block.litter;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.Optional;

/** A rock, which is often a piece of the ore below. A magnifying glass tells which one, without picking it up. */
public final class RockBlock extends LitterBlock implements EntityBlock, ToolTarget {
    /** One in so many looks at a flint ends in a song. */
    private static final int SONG_RARITY = 1000;

    public RockBlock(boolean placed) {
        super(placed, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE));
    }

    @Override
    public RockBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RockBlockEntity(pos, state);
    }

    @Override
    public LitterShape shapeAt(BlockPos pos) {
        return LitterShape.ofRock(pos);
    }

    @Override
    protected ItemStack pieces(LevelReader level, BlockPos pos, int count) {
        return pieces(level, level.getBlockEntity(pos) instanceof RockBlockEntity rock ? rock.rock() : ItemStack.EMPTY, count);
    }

    @Override
    protected ItemStack dropped(LootParams.Builder params, BlockPos pos, int count) {
        return pieces(params.getLevel(), params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof RockBlockEntity rock
                ? rock.rock() : ItemStack.EMPTY, count);
    }

    private ItemStack pieces(LevelReader level, ItemStack rock, int count) {
        if (rock.isEmpty()) return MaterialItemLookup.stack("rockGt", RockMaterials.ofDimension(level), count);
        return isPlaced() ? rock.copy() : rock.copyWithCount(count);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.isSecondaryUseActive()) {
            pickUp(level, pos, context.getPlayer());
            return 0;
        }
        ItemStack rock = level.getBlockEntity(pos) instanceof RockBlockEntity entity ? entity.rock() : ItemStack.EMPTY;
        describe(level, rock).ifPresent(text -> ToolTarget.tell(context, text));
        return LOOKING;
    }

    private static Optional<Component> describe(Level level, ItemStack rock) {
        if (rock.isEmpty()) return Optional.of(plain(level.dimension()));
        if (rock.is(Items.FLINT)) {
            return Optional.of(message(level.random.nextInt(SONG_RARITY) == 0 ? "flintstones" : "flint", ChatFormatting.GRAY));
        }
        return MaterialItemLookup.contentOf(rock).map(content -> describe(content.material()));
    }

    private static Component plain(ResourceKey<Level> dimension) {
        String text = dimension == Level.NETHER ? "rack" : dimension == Level.END ? "end" : "rock";
        return message(text, ChatFormatting.GRAY);
    }

    private static Component describe(Material material) {
        return switch (material.name()) {
            case "MeteoricIron", "Meteorite" -> message("meteorite", ChatFormatting.GOLD);
            case "AncientDebris" -> message("debris", ChatFormatting.LIGHT_PURPLE);
            case "Stone" -> message("rock", ChatFormatting.GRAY);
            case "Netherrack" -> message("rack", ChatFormatting.GRAY);
            case "Endstone" -> message("end", ChatFormatting.GRAY);
            case "PetrifiedWood" -> message("wood", ChatFormatting.GRAY).append(Component.literal(">:]").withStyle(ChatFormatting.BLACK));
            default -> {
                if (material.hasTag(MaterialTags.GLOWING)) yield message("glowing", ChatFormatting.YELLOW);
                boolean isStone = material.hasTag(MaterialTags.STONE);
                yield message(isStone ? "consists_of" : "bearing", ChatFormatting.GRAY,
                        Component.literal(material.displayName()).withStyle(isStone ? ChatFormatting.WHITE : ChatFormatting.AQUA));
            }
        };
    }

    private static MutableComponent message(String key, ChatFormatting color, Object... values) {
        return Component.translatable("message.gregtech.rock." + key, values).withStyle(color);
    }
}
