package gregtech.integration.polymorph;

import gregtech.GregTech;
import gregtech.machine.basic.BasicMachineMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Tells the server which recipe a player chose in the open machine.
 *
 * <p>Polymorph's own message only works for recipes that Minecraft knows, and machine recipes are worked out from rules.
 *
 * @param icon see {@link gregtech.recipe.MachineRecipe#icon()}
 */
record ChooseRecipePayload(ItemStack icon) implements CustomPacketPayload {
    static final Type<ChooseRecipePayload> TYPE = new Type<>(GregTech.id("choose_recipe"));
    static final StreamCodec<RegistryFriendlyByteBuf, ChooseRecipePayload> STREAM_CODEC =
            StreamCodec.composite(ItemStack.STREAM_CODEC, ChooseRecipePayload::icon, ChooseRecipePayload::new);

    void apply(Player player) {
        if (player.containerMenu instanceof BasicMachineMenu menu && menu.stillValid(player)) {
            MachineRecipeChoice.of(menu.machine()).choose(icon);
        }
    }

    @Override
    public Type<ChooseRecipePayload> type() {
        return TYPE;
    }
}
