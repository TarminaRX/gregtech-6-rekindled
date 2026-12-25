package gregtech.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import gregtech.fluid.world.WaterlikeBlock;
import net.minecraft.world.entity.GlowSquid;
import net.minecraft.world.entity.ai.behavior.TryFindLandNearWater;
import net.minecraft.world.entity.ai.behavior.TryFindWater;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.SoulSandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fish, kelp, bubbles and the like ask for the water block of vanilla by name, although any water would do. Here all water of the sea,
 * rivers and swamps counts for them.
 */
@Mixin(value = {
        WaterAnimal.class, TropicalFish.class, GlowSquid.class, TryFindWater.class, TryFindLandNearWater.class, GroundPathNavigation.class,
        FishingHook.class, BoneMealItem.class, KelpBlock.class, SeagrassBlock.class, SeaPickleBlock.class, BubbleColumnBlock.class,
        MagmaBlock.class, SoulSandBlock.class
}, targets = {
        "net.minecraft.world.entity.animal.Turtle$TurtleGoHomeGoal", "net.minecraft.world.entity.animal.Turtle$TurtleGoToWaterGoal",
        "net.minecraft.world.entity.animal.Turtle$TurtlePathNavigation", "net.minecraft.world.entity.monster.Drowned$DrownedGoToWaterGoal"
})
abstract class AnyWaterMixin {
    @WrapOperation(method = "*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private static boolean gregtech$countAllWater(BlockState state, Block block, Operation<Boolean> original) {
        return original.call(state, block) || block == Blocks.WATER && state.getBlock() instanceof WaterlikeBlock;
    }
}
