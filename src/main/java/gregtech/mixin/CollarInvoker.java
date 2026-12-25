package gregtech.mixin;

import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.DyeColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets something else than dye change the colour of a collar. */
@Mixin({Wolf.class, Cat.class})
public interface CollarInvoker {
    @Invoker("setCollarColor")
    void gregtech$setCollarColor(DyeColor color);
}
