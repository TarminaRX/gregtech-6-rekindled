package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import gregtech.GregTech;
import gregtech.resource.ToolAssets;
import gregtech.tool.MaterialToolItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Swings a tool across the screen while its owner blocks with it, as 1.7.10 did with swords. The game of today only knows shields. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class BlockingPose implements IClientItemExtensions {
    private BlockingPose() {}

    @SubscribeEvent
    static void register(RegisterClientExtensionsEvent event) {
        Item[] tools = ToolAssets.tools().map(tool -> (MaterialToolItem) tool.get()).filter(MaterialToolItem::canBlock).toArray(Item[]::new);
        event.registerItem(new BlockingPose(), tools);
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack poses, LocalPlayer player, HumanoidArm arm, ItemStack tool, float partialTick, float equipping, float swinging) {
        if (!player.isUsingItem() || player.getUseItem() != tool) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // Where every item is held.
        poses.translate(side * 0.56F, -0.52F - equipping * 0.6F, -0.72F);
        poses.translate(side * -0.14142136F, 0.08F, 0.14142136F);
        poses.mulPose(Axis.XP.rotationDegrees(-102.25F));
        poses.mulPose(Axis.YP.rotationDegrees(side * 13.365F));
        poses.mulPose(Axis.ZP.rotationDegrees(side * 78.05F));
        return true;
    }
}
