package gregtech.food;

import gregtech.GregTech;
import gregtech.config.GTConfig;
import gregtech.registry.GTFood;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.animal.horse.ZombieHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** What animals leave behind besides the drops of vanilla: meat of dogs and horses, hooves, horns and tusks, and better pieces of pork and beef. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class AnimalDrops {
    private static final int SCRAP_MEAT = 1998;
    private static final int HOGLIN_TUSK = 12_401;
    private static final int COW_HOOF = 12_501;
    private static final int HORSE_HOOF = 12_502;
    private static final int COW_HORN = 12_601;

    private static final int PERCENT = 100;
    private static final int PART_CHANCE = 25;
    private static final int PART_CHANCE_PER_LOOTING = 5;

    /** Two items of food, raw and cooked. */
    private record Meat(int raw, int cooked) {
        ItemStack create(boolean isBurning) {
            return GTFood.food(isBurning ? cooked : raw).toStack();
        }
    }

    private static final Meat HAM = new Meat(1100, 1101);
    private static final Meat BACON = new Meat(1112, 1113);
    private static final Meat RIBS = new Meat(1200, 1201);
    private static final Meat RIB_EYE = new Meat(1210, 1211);
    private static final Meat DOG = new Meat(1300, 1301);
    private static final Meat HORSE = new Meat(1500, 1501);
    private static final Meat MULE = new Meat(1510, 1511);
    private static final Meat DONKEY = new Meat(1520, 1521);
    private static final int MULE_HOOF = 12_503;
    private static final int DONKEY_HOOF = 12_504;
    private static final ItemLike[] HORSES = horses(true, true);
    private static final ItemLike[] COOKED_HORSES = horses(true, false);
    private static final TagKey<Item> MEAT_SUBSTITUTE = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "foods/meat_substitute"));

    private AnimalDrops() {}

    private static ItemLike[] horses(boolean cooked, boolean raw) {
        List<ItemLike> all = new ArrayList<>();
        for (Meat meat : List.of(HORSE, MULE, DONKEY)) {
            if (raw) all.add(() -> GTFood.food(meat.raw).get());
            if (cooked) all.add(() -> GTFood.food(meat.cooked).get());
        }
        return all.toArray(ItemLike[]::new);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead instanceof Player || !(dead.level() instanceof ServerLevel level)) return;
        int looting = 0;
        if (event.getSource().getEntity() instanceof LivingEntity killer) {
            Holder<Enchantment> enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
            looting = EnchantmentHelper.getEnchantmentLevel(enchantment, killer);
        }
        // What a kind of animal adds counts as meat as well, as in the original.
        for (ItemStack stack : extra(dead, looting, dead.isOnFire(), level.random)) event.getDrops().add(drop(dead, stack));
        if (!GTConfig.Server.MOBS_DROP_MEAT.get()) return;
        for (ItemStack scrap : improve(event.getDrops(), dead.isOnFire(), level.random)) event.getDrops().add(drop(dead, scrap));
    }

    private static ItemEntity drop(LivingEntity dead, ItemStack stack) {
        return new ItemEntity(dead.level(), dead.getX(), dead.getY(), dead.getZ(), stack);
    }

    /** What a kind of animal adds. Young ones add nothing. */
    static List<ItemStack> extra(LivingEntity dead, int looting, boolean isBurning, RandomSource random) {
        List<ItemStack> drops = new ArrayList<>();
        if (dead.isBaby()) return drops;
        switch (dead) {
            case Wolf wolf -> addMeat(drops, DOG, random.nextInt(3) + more(looting, random), isBurning);
            case Cow cow -> {
                addParts(drops, COW_HOOF, 4, PERCENT, looting, random);
                addParts(drops, COW_HORN, 2, PERCENT, looting, random);
            }
            case Hoglin hoglin -> addParts(drops, HOGLIN_TUSK, 2, PERCENT, looting, random);
            case Zoglin zoglin -> addParts(drops, HOGLIN_TUSK, 2, 2 * PERCENT, looting, random);
            case AbstractHorse horse -> addHorse(drops, horse, looting, isBurning, random);
            // The original did this for the rabbits of a mod that brought them back from newer versions.
            case Rabbit rabbit -> {
                if (random.nextInt(PERCENT) <= 10 + looting) drops.add(new ItemStack(Items.CARROT));
            }
            default -> {}
        }
        return drops;
    }

    /** The better the horse, the more there is of it. */
    private static void addHorse(List<ItemStack> drops, AbstractHorse horse, int looting, boolean isBurning, RandomSource random) {
        int meat = 1 + random.nextInt(3) + more(looting, random);
        if (random.nextInt(Math.max(1, 10 - (int) (horse.getAttributeValue(Attributes.JUMP_STRENGTH) * 10))) == 0) meat += 1 + random.nextInt(looting + 1) / 2;
        if (random.nextInt(Math.max(1, 30 - (int) horse.getMaxHealth())) == 0) meat += 1 + random.nextInt(looting + 1) / 2;
        switch (horse) {
            case Horse living -> {
                addMeat(drops, HORSE, meat, isBurning);
                addParts(drops, HORSE_HOOF, 4, PERCENT, looting, random);
            }
            case Donkey living -> {
                addMeat(drops, DONKEY, meat, isBurning);
                addParts(drops, DONKEY_HOOF, 4, PERCENT, looting, random);
            }
            case Mule living -> {
                addMeat(drops, MULE, meat, isBurning);
                addParts(drops, MULE_HOOF, 4, PERCENT, looting, random);
            }
            case ZombieHorse undead -> addUndead(drops, Items.ROTTEN_FLESH, meat, looting, random);
            case SkeletonHorse undead -> addUndead(drops, Items.BONE, meat, looting, random);
            // Llamas and camels are newer than the original.
            default -> {}
        }
    }

    private static void addUndead(List<ItemStack> drops, Item remains, int count, int looting, RandomSource random) {
        for (int i = 0; i < count; i++) drops.add(new ItemStack(remains));
        addParts(drops, HORSE_HOOF, 4, 2 * PERCENT, looting, random);
    }

    private static int more(int looting, RandomSource random) {
        return looting > 0 ? random.nextInt(looting + 1) : 0;
    }

    private static void addMeat(List<ItemStack> drops, Meat meat, int count, boolean isBurning) {
        for (int i = 0; i < count; i++) drops.add(meat.create(isBurning));
    }

    private static void addParts(List<ItemStack> drops, int part, int most, int outOf, int looting, RandomSource random) {
        for (int i = 0; i < most; i++) {
            if (random.nextInt(outOf) <= PART_CHANCE + looting * PART_CHANCE_PER_LOOTING) drops.add(GTFood.food(part).toStack());
        }
    }

    /** Turns some of the pork, beef and horse into something better. @return scraps, which any meat may come with */
    static List<ItemStack> improve(Collection<ItemEntity> drops, boolean isBurning, RandomSource random) {
        List<ItemStack> scraps = new ArrayList<>();
        int number = random.nextInt(6);
        for (ItemEntity entity : drops) {
            ItemStack stack = entity.getItem();
            if (isMeat(stack) && random.nextInt(3) == 0) scraps.add(GTFood.food(SCRAP_MEAT).toStack());
            boolean isPork = isAnyOf(stack, Items.PORKCHOP, Items.COOKED_PORKCHOP);
            boolean isBeef = isAnyOf(stack, Items.BEEF, Items.COOKED_BEEF);
            boolean isCooked = isBurning || isAnyOf(stack, Items.COOKED_PORKCHOP, Items.COOKED_BEEF);
            if (isPork && number % 3 == 0) entity.setItem(HAM.create(isCooked).copyWithCount(stack.getCount()));
            if (isPork && number % 3 == 1) entity.setItem(BACON.create(isCooked).copyWithCount(Math.min(Item.DEFAULT_MAX_STACK_SIZE, stack.getCount() * (3 + random.nextInt(3)))));
            if (isBeef && number % 3 == 0) entity.setItem(RIBS.create(isCooked).copyWithCount(stack.getCount()));
            if (isBeef && number % 3 == 1) entity.setItem(RIB_EYE.create(isCooked).copyWithCount(stack.getCount()));
            boolean isHorse = isAnyOf(stack, HORSES);
            if (isHorse && number % 2 == 0) entity.setItem(RIBS.create(isBurning || isAnyOf(stack, COOKED_HORSES)).copyWithCount(stack.getCount()));
            number++;
        }
        return scraps;
    }

    /** What the original called listAllmeatraw and listAllmeatcooked. Rotten flesh is not, unlike in the tag of vanilla. */
    private static boolean isMeat(ItemStack stack) {
        boolean meat = stack.is(Tags.Items.FOODS_RAW_MEAT) || stack.is(Tags.Items.FOODS_COOKED_MEAT)
                || stack.is(Tags.Items.FOODS_RAW_FISH) || stack.is(Tags.Items.FOODS_COOKED_FISH);
        return meat && !stack.is(MEAT_SUBSTITUTE);
    }

    private static boolean isAnyOf(ItemStack stack, ItemLike... items) {
        for (ItemLike item : items) if (stack.is(item.asItem())) return true;
        return false;
    }
}
