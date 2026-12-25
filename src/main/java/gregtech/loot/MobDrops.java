package gregtech.loot;

import gregtech.GregTech;
import gregtech.config.GTConfig.Server;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.resource.MaterialItemTags;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What monsters leave behind in the original besides vanilla's drops: junk, bags of loot, books, and lead instead of iron.
 * See its {@code Override_Drops}. Meat, hooves, horns and tusks of animals and carrots of rabbits are
 * {@code gregtech.food.AnimalDrops}, and heads
 * are {@code Beheading}. Mobs of other mods that the original knew, such as miners who carried dynamite and beer, do not
 * exist for this version.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class MobDrops {
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";
    private static final String BOOKS = "gregtech:gt.multiitem.books";
    private static final int SAPLING_BAG = 13_000;
    private static final int SEED_BAG = 13_001;
    private static final int MATCH = 5000;
    private static final int MUD_BALL = 12_300;
    private static final int MILK = 1100;
    private static final int CLOUDED_BOTTLE = 32_761;
    private static final int GUIDE_BOOK = 32_765;
    private static final int DICTIONARY = 32_766;
    private static final List<Integer> RAISINS = List.of(101, 61, 71, 64, 67, 101);
    private static final List<Integer> SPIDER_COOKIES = List.of(2005, 2003, 2005);

    private static final Set<Item> WOODEN_TOOLS = Set.of(Items.WOODEN_SWORD, Items.WOODEN_PICKAXE, Items.WOODEN_SHOVEL, Items.WOODEN_AXE, Items.WOODEN_HOE);
    private static final Set<Item> STONE_TOOLS = Set.of(Items.STONE_SWORD, Items.STONE_PICKAXE, Items.STONE_SHOVEL, Items.STONE_AXE, Items.STONE_HOE);
    /** Iron and steel in these forms become lead. */
    private static final List<String> LEADEN_FORMS = List.of("plate", "ingot", "chunkGt", "nugget");
    private static final Map<String, TagKey<Item>> IRON_OR_STEEL = new ConcurrentHashMap<>();

    private MobDrops() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead instanceof Player || !(dead.level() instanceof ServerLevel level)) return;
        int looting = 0;
        if (event.getSource().getEntity() instanceof LivingEntity killer) {
            Holder<Enchantment> enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
            looting = EnchantmentHelper.getEnchantmentLevel(enchantment, killer);
        }
        List<ItemEntity> entities = List.copyOf(event.getDrops());
        List<ItemStack> changed = drops(dead, entities.stream().map(ItemEntity::getItem).toList(), looting, event.isRecentlyHit(), level.random);
        // The first ones are what was there, changed or not, and the rest is new.
        for (int i = 0; i < changed.size(); i++) {
            if (i < entities.size()) entities.get(i).setItem(changed.get(i));
            else event.getDrops().add(new ItemEntity(level, dead.getX(), dead.getY(), dead.getZ(), changed.get(i)));
        }
    }

    /**
     * What a mob leaves.
     *
     * @param drops      what vanilla and other mods let it drop
     * @param playerKill whether a player hit it recently
     */
    public static List<ItemStack> drops(LivingEntity dead, List<ItemStack> drops, int looting, boolean playerKill, RandomSource random) {
        List<ItemStack> all = new ArrayList<>(drops);
        int rare = random.nextInt(Math.max(36, 144 - looting * 3));
        boolean replaceIron = add(dead, all, looting, playerKill, rare == 0, random);
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            ItemStack stack = all.get(i);
            // Those that were there keep their places, even when empty. Of the new ones, what does not exist yet is left out.
            if (i < drops.size() || !stack.isEmpty()) result.add(stack.isEmpty() ? stack : change(stack, looting, playerKill, replaceIron, random));
        }
        if (Server.MOBS_DROP_NAME.get() && dead instanceof Mob mob && mob.isPersistenceRequired() && mob.hasCustomName()) {
            ItemStack tag = new ItemStack(Items.NAME_TAG);
            tag.set(DataComponents.CUSTOM_NAME, mob.getCustomName());
            result.add(tag);
        }
        return result;
    }

    /** @return whether iron and steel become lead */
    private static boolean add(LivingEntity dead, List<ItemStack> drops, int looting, boolean playerKill, boolean isRare, RandomSource random) {
        if (dead instanceof Animal && dead.isBaby()) return true;
        switch (dead) {
            case ZombifiedPiglin piglin -> {
                if (!Server.MOBS_DROP_JUNK.get()) return true;
                if (chance(random, 2)) drops.add(material("stick", "Crimsonwood"));
                if (playerKill) {
                    if (chance(random, 2)) drops.add(random.nextBoolean() ? material("rockGt", "Netherrack") : new ItemStack(Items.FLINT));
                    if (chance(random, 5)) drops.add(new ItemStack(Items.BONE));
                    if (chance(random, 10)) drops.add(material("rockGt", "Gold"));
                    if (chance(random, 20)) drops.add(old(OldItems.SMALL_THINGS, MATCH, 1));
                }
            }
            case Zombie zombie -> {
                if (!playerKill) return true;
                if (chance(random, 50)) drops.add(old(OldItems.SMALL_THINGS, SAPLING_BAG, 1));
                if (chance(random, 50)) drops.add(old(OldItems.SMALL_THINGS, SEED_BAG, 1));
                if (Server.MOBS_DROP_JUNK.get()) {
                    if (chance(random, 2)) drops.add(random.nextBoolean() ? material("rockGt", "Stone") : new ItemStack(Items.FLINT));
                    if (chance(random, 5)) drops.add(new ItemStack(Items.STICK));
                    if (chance(random, 10)) drops.add(old(FOOD, MUD_BALL, 1));
                    if (chance(random, 20)) drops.add(old(OldItems.SMALL_THINGS, MATCH, 1));
                    if (isRare) drops.add(old(FOOD, RAISINS.get(random.nextInt(RAISINS.size())), 1));
                }
                if (Server.MOBS_DROP_BOOK.get() && zombie instanceof ZombieVillager) {
                    drops.add(old(BOOKS, GUIDE_BOOK, 1 + random.nextInt(3)));
                    drops.add(old(BOOKS, DICTIONARY, 1 + random.nextInt(3)));
                }
            }
            case Spider spider -> {
                if (!playerKill && chance(random, 4)) drops.add(new ItemStack(Items.SPIDER_EYE));
                if (playerKill && Server.MOBS_DROP_JUNK.get() && isRare) {
                    ItemStack cookie = old(FOOD, SPIDER_COOKIES.get(random.nextInt(SPIDER_COOKIES.size())), 1);
                    if (!cookie.isEmpty()) cookie.set(DataComponents.CUSTOM_NAME, Component.literal("Spider Cookie"));
                    drops.add(cookie);
                }
            }
            case AbstractSkeleton skeleton -> {
                if (playerKill && Server.MOBS_DROP_JUNK.get() && isRare) {
                    int pick = random.nextInt(8);
                    drops.add(pick < 4 ? old(BOTTLES, MILK, 1) : material("arrowGtWood", pick < 7 ? "Bronze" : "DamascusSteel"));
                }
            }
            case Witch witch -> {
                if (playerKill || isRare) drops.add(old(BOTTLES, CLOUDED_BOTTLE, 1 + random.nextInt(looting + 1)));
            }
            case Rabbit rabbit -> {
                // Their carrots are food's.
                return false;
            }
            case Hoglin hoglin -> {
                return true;
            }
            case Zoglin zoglin -> {
                return true;
            }
            case Strider strider -> {
                return true;
            }
            case Wolf wolf -> {
                return true;
            }
            case AbstractHorse horse -> {
                return true;
            }
            case Sheep sheep -> {
                return true;
            }
            case Cow cow -> {
                return true;
            }
            case Pig pig -> {
                return true;
            }
            case Chicken chicken -> {
                return true;
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Fewer useless tools from farms, headless arrows, and lead from those that carried iron. */
    private static ItemStack change(ItemStack stack, int looting, boolean playerKill, boolean replaceIron, RandomSource random) {
        if (!playerKill && WOODEN_TOOLS.contains(stack.getItem())) return new ItemStack(Items.STICK);
        if (!playerKill && STONE_TOOLS.contains(stack.getItem())) return new ItemStack(Items.STICK, 2);
        if (Server.MOBS_DROP_JUNK.get() && stack.is(Items.ARROW) && random.nextInt(looting * 2 + 4) < 3) {
            ItemStack headless = material("arrowGtWood", "Empty").copyWithCount(stack.getCount());
            if (!headless.isEmpty()) return headless;
        }
        if (Server.MOBS_DROP_LEAD.get() && replaceIron) {
            for (String form : LEADEN_FORMS) {
                if (stack.is(ironOrSteel(form))) {
                    ItemStack lead = material(form, "Lead");
                    if (!lead.isEmpty()) return lead;
                }
            }
        }
        return stack;
    }


    private static TagKey<Item> ironOrSteel(String form) {
        return IRON_OR_STEEL.computeIfAbsent(form, name -> ItemTags.create(MaterialItemTags.tagOf(MaterialCatalog.get().form(name), "AnyIronOrSteel")));
    }

    private static boolean chance(RandomSource random, int oneIn) {
        return random.nextInt(oneIn) == 0;
    }

    private static ItemStack material(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }

    private static ItemStack old(String name, int meta, int count) {
        return OldItems.find(name, meta).stream().findFirst().map(item -> new ItemStack(item, count)).orElse(ItemStack.EMPTY);
    }
}
