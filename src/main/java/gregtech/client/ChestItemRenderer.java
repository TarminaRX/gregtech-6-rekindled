package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.machine.storage.ChestBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

/** Draws chests in inventories and hands like those in the world, but always closed. */
final class ChestItemRenderer extends BlockEntityWithoutLevelRenderer {
    static final IClientItemExtensions EXTENSIONS = new IClientItemExtensions() {
        private @Nullable ChestItemRenderer renderer;

        /** Models do not exist yet when items are registered. */
        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new ChestItemRenderer(Minecraft.getInstance());
            return renderer;
        }
    };

    private final Minecraft minecraft;
    private @Nullable ChestRenderer chests;

    private ChestItemRenderer(Minecraft minecraft) {
        super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
        this.minecraft = minecraft;
    }

    @Override
    public void onResourceManagerReload(ResourceManager resources) {
        chests = null;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ChestBlock block)) return;
        if (chests == null) chests = new ChestRenderer(minecraft.getEntityModels());
        chests.draw(block, Direction.SOUTH, 0, pose, buffers, light, overlay);
    }
}
