package gregtech.tool.gun;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.projectile.Enchanted;
import gregtech.projectile.ProjectileForm;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolWear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A gun of any material. Right click shoots the loaded bullet, sneaking takes the bullets out again or loads new ones. The original's
 * {@code Behavior_Gun}. Its own material decides how hard it hits, see {@link BulletHit}.
 */
public class GunItem extends MaterialToolItem {
    private static final float SHOT_VOLUME = 128;
    private static final float CLICK_VOLUME = 16;

    private final GunType type;

    public GunItem(GunType type) {
        super(type.properties());
        this.type = type;
    }

    public GunType type() {
        return type;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) rightClick(server, gun, player);
        return InteractionResultHolder.sidedSuccess(gun, level.isClientSide);
    }

    /** It shoots wherever it points, and blocks do not get to react. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack gun, UseOnContext context) {
        if (context.getPlayer() == null) return InteractionResult.PASS;
        if (context.getLevel() instanceof ServerLevel server) rightClick(server, gun, context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return InteractionResult.PASS;
    }

    void rightClick(ServerLevel level, ItemStack gun, Player player) {
        ItemStack bullet = Magazine.loaded(gun);
        if (player.isShiftKeyDown()) {
            if (bullet.isEmpty()) {
                Magazine.reload(gun, type, player, false);
                return;
            }
            if (!player.getInventory().add(bullet)) player.drop(bullet, false);
            click(player);
            Magazine.load(gun, ItemStack.EMPTY);
            return;
        }
        if (bullet.isEmpty()) {
            click(player);
            Magazine.load(gun, ItemStack.EMPTY);
            return;
        }
        GunShot.fire(level, gun, type, bullet.copyWithCount(1), player);
        play(player, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SHOT_VOLUME);
        int infinity = Enchanted.level(gun, Enchantments.INFINITY, level.registryAccess());
        if (!player.hasInfiniteMaterials() && level.random.nextInt(1 + infinity) == 0) {
            bullet.shrink(1);
            Magazine.load(gun, bullet);
            giveCasing(player, bullet);
        }
        ToolWear.addAndBreak(gun, GunType.WEAR_PER_SHOT, player);
    }

    /** The brass of the casing comes back as scrap. The gunpowder is gone. */
    private static void giveCasing(Player player, ItemStack bullet) {
        ProjectileForm form = ProjectileForm.formOf(bullet).orElseThrow();
        Material brass = MaterialCatalog.get().material("Brass");
        long scraps = form.form().amount() / MaterialCatalog.get().form("scrapGt").amount();
        ItemStack scrap = MaterialItemLookup.stack("scrapGt", brass, (int) scraps);
        if (!scrap.isEmpty() && !player.getInventory().add(scrap)) player.drop(scrap, false);
    }

    static void click(Player player) {
        play(player, SoundEvents.UI_BUTTON_CLICK.value(), CLICK_VOLUME);
    }

    private static void play(Player player, SoundEvent sound, float volume) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, GunSounds.nextPitch());
    }

    @Override
    public void appendHoverText(ItemStack gun, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(gun, context, lines, flag);
        lines.add(Component.translatable("tooltip.gregtech.gun.reload").withStyle(ChatFormatting.AQUA));
        ItemStack bullet = Magazine.loaded(gun);
        if (!bullet.isEmpty()) {
            lines.add(Component.empty().append(bullet.getHoverName().copy().withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" " + bullet.getCount()).withStyle(ChatFormatting.WHITE)));
        }
    }
}
