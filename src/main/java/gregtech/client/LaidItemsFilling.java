package gregtech.client;

import gregtech.GregTech;
import gregtech.block.misc.LaidItemsBlockEntity;
import gregtech.block.misc.LaidKind;
import gregtech.material.MaterialTags;
import gregtech.material.MatterState;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Ingots, plates or scrap in the colour of their material, as many as lie there. */
final class LaidItemsFilling implements FilledModel.Filling {
    private static final int RGB = 0xFFFFFF;

    private record Look(int color, boolean glows, int count) {}

    private final LaidKind kind;
    private final TextureAtlasSprite sides;
    private final TextureAtlasSprite top;
    private final Map<Look, List<BakedQuad>> faces = new ConcurrentHashMap<>();

    LaidItemsFilling(LaidKind kind, Function<ResourceLocation, TextureAtlasSprite> sprites) {
        this.kind = kind;
        sides = sprites.apply(GregTech.id(kind.texture() + "sides"));
        top = sprites.apply(GregTech.id(kind.texture() + "top"));
    }

    @Override
    public @Nullable Object of(ItemStack stack) {
        Content content = stack == null ? null : MaterialItemLookup.contentOf(stack).orElse(null);
        return content == null ? null : new Look(content.material().colors().opaqueArgb(MatterState.SOLID) & RGB, content.material().hasTag(MaterialTags.GLOWING), stack.getCount());
    }

    @Override
    public List<BakedQuad> facesOfItem(Object look) {
        return faces.computeIfAbsent((Look) look, this::bake);
    }

    @Override
    public List<BakedQuad> facesOfBlock(BlockState state, ModelData data) {
        Object look = of(data.get(LaidItemsBlockEntity.SHOWN));
        return look == null ? List.of() : facesOfItem(look);
    }

    private List<BakedQuad> bake(Look look) {
        List<BakedQuad> all = new ArrayList<>();
        for (AABB box : kind.boxes(look.count)) {
            Vector3f from = new Vector3f((float) box.minX, (float) box.minY, (float) box.minZ);
            Vector3f to = new Vector3f((float) box.maxX, (float) box.maxY, (float) box.maxZ);
            for (Direction side : Direction.values()) {
                all.add(FilledModel.face(from, to, side, side.getAxis().isVertical() ? top : sides, look.color, look.glows, null, BlockModelRotation.X0_Y0));
            }
        }
        return List.copyOf(all);
    }
}
