package gregtech.tool;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * How one kind of tool behaves, no matter what it is made of. {@link ToolTypes} has one for each kind.
 *
 * <p>Wear is in hundredths of what vanilla would call one point of durability. That is fine enough for a hammer to lose
 * a quarter of a point per block.
 *
 * @param headForm             the form that goes onto a rod to make the tool, or empty if it is crafted in one piece
 * @param materialAmount       how much material the tool contains, which decides how much scrap it leaves
 * @param allowsHead           whether a head of a material works. A wooden hammer, for example, would be another tool
 * @param mineable             the blocks it is the right tool for. It cannot break any others at all
 * @param wear                 what using it costs
 * @param attackDamage         damage on top of that of a bare hand and of the material
 * @param speedMultiplier      how fast it mines compared to a plain tool of the same material
 * @param speedRules           exceptions for some blocks; the first that applies counts
 * @param durabilityMultiplier durability compared to a plain tool of the same material
 * @param exhaustionPerHit     food exhaustion for each creature hit, on top of vanilla's 0.1
 * @param recoveryFactor       how much longer than usual a creature is untouchable after a hit
 * @param effects              special effects that a tool either has or not
 * @param rightClicks          what a right click does to blocks
 * @param useSound             what is heard when it does something to a block
 * @param layers               the pictures it is drawn with, from back to front
 */
public record ToolProperties(
        Optional<MaterialForm> headForm, long materialAmount, Predicate<Material> allowsHead, TagKey<Block> mineable,
        Wear wear, float attackDamage, float speedMultiplier, List<SpeedRule> speedRules, float durabilityMultiplier,
        float exhaustionPerHit, float recoveryFactor, List<Effect> effects, List<RightClick> rightClicks,
        Supplier<SoundEvent> useSound, List<ToolLayer> layers) {

    /**
     * @param perBlock      for a block of hardness 1; harder blocks cost more in proportion
     * @param perConversion for each dropped item the tool turns into something else
     * @param perCraft      for each use in a crafting grid
     * @param perHit        for each creature hit
     * @param perUse        for using it on a block at normal effort
     */
    public record Wear(long perBlock, long perConversion, long perCraft, long perHit, long perUse) {}

    /** Changes a block into another one, such as grass into a path. */
    public record RightClick(ItemAbility ability, SoundEvent sound, long wear) {}

    public enum Effect {
        /** What it mines goes straight into the inventory. */
        COLLECTS_DROPS,
        /** Hits hurt as if the target had no armour. */
        IGNORES_ARMOR,
        /** Golems take double damage. */
        BREAKS_GOLEMS,
        /** Whoever breaks it does not get tired of it. */
        BREAKS_HARMLESSLY
    }

    public boolean has(Effect effect) {
        return effects.contains(effect);
    }

    /** The speed on a block that the tool can mine, compared to its usual one. */
    public float speedFactor(BlockState state) {
        return speedRules.stream().filter(rule -> rule.blocks().test(state)).findFirst().map(SpeedRule::factor).orElse(1F);
    }

    /** A tool that is assembled from a head and a rod. */
    static Builder withHead(String form, String mineable) {
        MaterialForm head = MaterialCatalog.get().form(form);
        return new Builder(Optional.of(head), head.amount(), mineable);
    }

    /** A tool that is crafted in one piece. */
    static Builder inOnePiece(long materialAmount, String mineable) {
        return new Builder(Optional.empty(), materialAmount, mineable);
    }

    /** Starts out with what the original gives a tool that says nothing else. */
    static final class Builder {
        private static final float VANILLA_EXHAUSTION = 0.1F;

        private final Optional<MaterialForm> headForm;
        private final long materialAmount;
        private final TagKey<Block> mineable;
        private final List<SpeedRule> speedRules = new ArrayList<>();
        private final List<RightClick> rightClicks = new ArrayList<>();
        private Predicate<Material> allowsHead = material -> true;
        private Wear wear = new Wear(100, 100, 100, 100, 100);
        private float attackDamage = 1;
        private float speedMultiplier = 1;
        private float durabilityMultiplier = 1;
        private float exhaustionPerHit = 0.3F - VANILLA_EXHAUSTION;
        private float recoveryFactor = 1;
        private List<Effect> effects = List.of();
        private Supplier<SoundEvent> useSound = () -> SoundEvents.EMPTY;

        private Builder(Optional<MaterialForm> headForm, long materialAmount, String mineable) {
            this.headForm = headForm;
            this.materialAmount = materialAmount;
            this.mineable = TagKey.create(Registries.BLOCK, GregTech.id("mineable/" + mineable));
        }

        Builder heads(Predicate<Material> allowed) {
            allowsHead = allowed;
            return this;
        }

        Builder wear(long perBlock, long perConversion, long perCraft, long perHit, long perUse) {
            wear = new Wear(perBlock, perConversion, perCraft, perHit, perUse);
            return this;
        }

        Builder damage(float damage) {
            attackDamage = damage;
            return this;
        }

        Builder speed(float multiplier) {
            speedMultiplier = multiplier;
            return this;
        }

        Builder speedOn(Predicate<BlockState> blocks, float factor) {
            speedRules.add(new SpeedRule(blocks, factor));
            return this;
        }

        Builder durability(float multiplier) {
            durabilityMultiplier = multiplier;
            return this;
        }

        /** @param perHit the original's number, which includes what vanilla takes */
        Builder exhaustion(float perHit) {
            exhaustionPerHit = perHit - VANILLA_EXHAUSTION;
            return this;
        }

        Builder recovery(float factor) {
            recoveryFactor = factor;
            return this;
        }

        Builder effects(Effect... values) {
            effects = List.of(values);
            return this;
        }

        Builder rightClick(ItemAbility ability, SoundEvent sound, long wearPerUse) {
            rightClicks.add(new RightClick(ability, sound, wearPerUse));
            return this;
        }

        Builder useSound(Supplier<SoundEvent> sound) {
            useSound = sound;
            return this;
        }

        ToolProperties drawnWith(ToolLayer... layers) {
            return new ToolProperties(headForm, materialAmount, allowsHead, mineable, wear, attackDamage, speedMultiplier,
                    List.copyOf(speedRules), durabilityMultiplier, exhaustionPerHit, recoveryFactor, effects,
                    List.copyOf(rightClicks), useSound, List.of(layers));
        }
    }
}
