package gregtech.registry;

import com.mojang.serialization.Codec;
import gregtech.GregTech;
import gregtech.block.building.BoosterTrackBlock;
import gregtech.block.building.BuildingKind;
import gregtech.block.building.ColoredBlock;
import gregtech.block.building.ColoredSlabBlock;
import gregtech.block.building.DetectorTrackBlock;
import gregtech.block.building.FoamCanItem;
import gregtech.block.building.FoamSprayItem;
import gregtech.block.building.OwnedFoamBlock;
import gregtech.block.building.OwnedFoamBlockEntity;
import gregtech.block.building.PanelItem;
import gregtech.block.building.PanelOfColor;
import gregtech.block.building.PathBlock;
import gregtech.block.building.PlainTrackBlock;
import gregtech.block.building.RoadStripeBlock;
import gregtech.cover.Cover;
import gregtech.item.DescribedItem;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import gregtech.pipe.ConnectorFoam;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Registers building blocks that are made and not found: concrete, asphalt, construction foam and glass in sixteen colours,
 * their slabs and panels, the cans for foam, paths and rails.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTBuildingBlocks {
    private static final String PATHS = "gregtech:gt.block.paths";
    private static final String RAILS = "gregtech:gt.block.rail.";
    private static final int EMPTY_CAN_ID = 999;
    private static final int FIRST_SPRAY = 1100;
    private static final int FIRST_OWNED_SPRAY = 1132;
    private static final int REMOVER_ID = 1196;
    private static final int HARDENER_ID = 1198;
    private static final int OWNED_FOAM_ID = 32_765;
    /** Panels of three kinds follow each other, with sixteen colours each. */
    private static final int FIRST_PANEL = 32_452;
    private static final List<BuildingKind> PANEL_KINDS = List.of(BuildingKind.CONCRETE, BuildingKind.FOAM, BuildingKind.ASPHALT);
    private static final int COLORS = 16;
    private static final String SLEEPERS = "WoodTreated";
    private static final int SIDES = 6;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /** What a rail does besides guiding minecarts. */
    public enum TrackKind {
        PLAIN("track", "", "Track"), BOOSTER("booster_track", "booster.", "Booster Track"), DETECTOR("detector_track", "detector.", "Detector Track");

        private final String path;
        private final String original;
        private final String englishName;

        TrackKind(String path, String original, String englishName) {
            this.path = path;
            this.original = original;
            this.englishName = englishName;
        }

        public String path() {
            return path;
        }

        public String englishName() {
            return englishName;
        }
    }

    /**
     * What rails are made of.
     *
     * @param name         as in the identifiers
     * @param material     name of the material, or of the group that will do for crafting
     * @param conductor    what the middle of a booster is made of
     * @param speed        in blocks per tick
     * @param harvestLevel one less than that of the material
     */
    public record TrackMaterial(String name, String englishName, String material, String conductor, float speed, float resistance, int harvestLevel) {
        String original() {
            return name.replace("_", "");
        }
    }

    public record Track(TrackKind kind, TrackMaterial material, DeferredBlock<? extends Block> block) {}

    private static final List<TrackMaterial> TRACK_MATERIALS = List.of(
            new TrackMaterial("aluminium", "Aluminium", "Aluminium", "Silver", 0.2F, 6, 1),
            new TrackMaterial("bronze", "Bronze", "Bronze", "Silver", 0.3F, 8, 1),
            new TrackMaterial("magnalium", "Magnalium", "Magnalium", "Silver", 0.6F, 12, 1),
            new TrackMaterial("steel", "Steel", "AnyIronSteel", "Gold", 0.6F, 12, 1),
            new TrackMaterial("stainless_steel", "Stainless Steel", "StainlessSteel", "Gold", 0.8F, 10, 1),
            new TrackMaterial("tungsten", "Tungsten", "AnyTungsten", "Electrum", 1, 20, 2),
            new TrackMaterial("titanium", "Titanium", "Titanium", "Electrum", 1.2F, 16, 2),
            new TrackMaterial("tungsten_steel", "Tungstensteel", "Tungstensteel", "Platinum", 1.4F, 20, 3),
            new TrackMaterial("tungsten_carbide", "Tungstencarbide", "TungstenCarbide", "Platinum", 1.6F, 24, 3),
            new TrackMaterial("adamantium", "Adamantium", "Adamantium", "OsmiumElemental", 4, 100, 4));

    private static final Map<BuildingKind, Map<DyeColor, DeferredBlock<ColoredBlock>>> COLORED = new EnumMap<>(BuildingKind.class);
    private static final Map<BuildingKind, Map<DyeColor, DeferredBlock<ColoredSlabBlock>>> SLABS = new EnumMap<>(BuildingKind.class);
    private static final Map<Integer, DeferredItem<PanelItem>> PANELS = new LinkedHashMap<>();
    private static final Map<Integer, DeferredItem<? extends Item>> CANS = new LinkedHashMap<>();
    private static final List<Track> TRACKS = new ArrayList<>();

    /** The colours in the order of the original. */
    private static final List<DyeColor> IN_ORDER = IntStream.range(0, COLORS).mapToObj(meta -> DyeColor.byId(COLORS - 1 - meta)).toList();

    static {
        for (BuildingKind kind : BuildingKind.values()) {
            Map<DyeColor, DeferredBlock<ColoredBlock>> blocks = new LinkedHashMap<>();
            Map<DyeColor, DeferredBlock<ColoredSlabBlock>> slabs = new LinkedHashMap<>();
            for (DyeColor color : IN_ORDER) {
                blocks.put(color, register(kind.path() + "/" + color.getName(), () -> new ColoredBlock(kind, color)));
                slabs.put(color, register(kind.slabPath() + "/" + color.getName(), () -> new ColoredSlabBlock(kind, color)));
            }
            COLORED.put(kind, Collections.unmodifiableMap(blocks));
            SLABS.put(kind, Collections.unmodifiableMap(slabs));
        }
        for (int id = 0; id < PANEL_KINDS.size() * COLORS; id++) {
            BuildingKind kind = PANEL_KINDS.get(id / COLORS);
            DyeColor color = IN_ORDER.get(id % COLORS);
            PANELS.put(FIRST_PANEL + id, ITEMS.register(kind.path() + "_panel/" + color.getName(), () -> new PanelItem(kind, color)));
        }
        for (TrackKind kind : TrackKind.values()) {
            for (TrackMaterial material : TRACK_MATERIALS) {
                float speed = material.speed;
                float resistance = material.resistance;
                TRACKS.add(new Track(kind, material, register(kind.path + "/" + material.name, switch (kind) {
                    case PLAIN -> () -> new PlainTrackBlock(speed, resistance);
                    case BOOSTER -> () -> new BoosterTrackBlock(speed, resistance);
                    case DETECTOR -> () -> new DetectorTrackBlock(speed, resistance);
                })));
            }
        }
    }

    public static final DeferredBlock<PathBlock> PATH = register("path/dirt", PathBlock::new);
    public static final DeferredBlock<RoadStripeBlock> ROAD_STRIPE = register("road_stripe", RoadStripeBlock::new);

    /** Only a can makes it, so it is in no creative tab. */
    public static final DeferredBlock<OwnedFoamBlock> OWNED_FOAM = register("owned_construction_foam", OwnedFoamBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OwnedFoamBlockEntity>> OWNED_FOAM_ENTITY =
            BLOCK_ENTITIES.register("owned_construction_foam", () -> BlockEntityType.Builder.of(OwnedFoamBlockEntity::new, OWNED_FOAM.get()).build(null));

    /** How much is left in a can, in tenths of a block. A full one does not have it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SPRAY_LEFT = registerNumber("spray_left");
    /** The number of a {@link FoamSprayItem.Mode}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SPRAY_MODE = registerNumber("spray_mode");

    /** What is around a pipe, a wire or an axle, and the same on its item. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ConnectorFoam>> CONNECTOR_FOAM = ATTACHMENTS.register("connector_foam", () ->
            AttachmentType.<ConnectorFoam>builder(() -> {
                throw new IllegalStateException("Foam has to be sprayed on");
            }).serialize(new ConnectorFoam.Serializer()).sync(new ConnectorFoam.SyncHandler()).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ConnectorFoam>> FOAM_ON_ITEM =
            COMPONENTS.registerComponentType("connector_foam", builder -> builder.persistent(ConnectorFoam.CODEC).networkSynchronized(ConnectorFoam.STREAM_CODEC));

    public static final DeferredItem<DescribedItem> EMPTY_CAN = ITEMS.register("spray_can/empty", DescribedItem::new);

    static {
        CANS.put(EMPTY_CAN_ID, EMPTY_CAN);
        // Used cans had the odd numbers.
        for (int meta = 0; meta < COLORS; meta++) {
            DyeColor color = IN_ORDER.get(meta);
            CANS.put(FIRST_SPRAY + 2 * meta, ITEMS.register("spray_can/construction_foam/" + color.getName(), () -> new FoamSprayItem(color, false)));
        }
        for (int meta = 0; meta < COLORS; meta++) {
            DyeColor color = IN_ORDER.get(meta);
            CANS.put(FIRST_OWNED_SPRAY + 2 * meta, ITEMS.register("spray_can/owned_construction_foam/" + color.getName(), () -> new FoamSprayItem(color, true)));
        }
        CANS.put(REMOVER_ID, ITEMS.register("spray_can/foam_remover", () -> new FoamCanItem(FoamCanItem.Effect.REMOVE)));
        CANS.put(HARDENER_ID, ITEMS.register("spray_can/foam_hardener", () -> new FoamCanItem(FoamCanItem.Effect.HARDEN)));

        TABS.register("building_blocks", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.building_blocks"))
                .icon(() -> block(BuildingKind.CONCRETE, DyeColor.LIGHT_GRAY).toStack())
                .displayItems((parameters, output) -> {
                    for (BuildingKind kind : BuildingKind.values()) {
                        COLORED.get(kind).values().forEach(output::accept);
                        SLABS.get(kind).values().forEach(output::accept);
                    }
                    PANELS.values().forEach(output::accept);
                    CANS.values().forEach(output::accept);
                    output.accept(PATH);
                    output.accept(ROAD_STRIPE);
                    TRACKS.forEach(track -> output.accept(track.block));
                    GTScaffolds.stream().forEach(output::accept);
                })
                .build());
    }

    private GTBuildingBlocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        TABS.register(modBus);
        GTScaffolds.register(modBus);
    }

    public static DeferredBlock<ColoredBlock> block(BuildingKind kind, DyeColor color) {
        return COLORED.get(kind).get(color);
    }

    public static DeferredBlock<ColoredSlabBlock> slab(BuildingKind kind, DyeColor color) {
        return SLABS.get(kind).get(color);
    }

    /** Everything that has a colour, whole blocks and slabs. */
    public static Stream<DeferredBlock<? extends ColoredBlock>> colored() {
        return Stream.concat(COLORED.values().stream(), SLABS.values().stream()).flatMap(blocks -> blocks.values().stream());
    }

    public static List<Track> tracks() {
        return Collections.unmodifiableList(TRACKS);
    }

    /** By their numbers in the original. */
    public static Map<Integer, DeferredItem<PanelItem>> panels() {
        return Collections.unmodifiableMap(PANELS);
    }

    /** Spray cans by their numbers in the original, the empty one included. */
    public static Map<Integer, DeferredItem<? extends Item>> cans() {
        return Collections.unmodifiableMap(CANS);
    }

    /** Says what panels do on machines. */
    static void addCoversTo(Map<Item, Cover> covers) {
        PANELS.values().forEach(panel -> covers.put(panel.get(), new PanelOfColor(panel.get())));
    }

    /** What blocks are made of. Panels and scaffolds are in the export. */
    public static Map<Item, List<MaterialAmount>> contents() {
        Map<Item, List<MaterialAmount>> contents = new HashMap<>();
        COLORED.forEach((kind, blocks) -> blocks.values().forEach(block -> contents.put(block.asItem(), kind.contents())));
        SLABS.forEach((kind, slabs) -> {
            List<MaterialAmount> half = kind.contents().stream().map(part -> new MaterialAmount(part.material(), part.amount() / 2)).toList();
            slabs.values().forEach(slab -> contents.put(slab.asItem(), half));
        });
        TRACKS.forEach(track -> contents.put(track.block.asItem(), contentsOf(track)));
        return contents;
    }

    /** A quarter of what is crafted into four of them, but without the pressure plate, which the original forgets. */
    private static List<MaterialAmount> contentsOf(Track track) {
        long eighth = MaterialUnits.UNIT / 8;
        String material = track.material.material;
        MaterialAmount redstone = new MaterialAmount("Redstone", 2 * eighth);
        return switch (track.kind) {
            case PLAIN -> List.of(new MaterialAmount(material, 3 * eighth), new MaterialAmount(SLEEPERS, 3 * eighth));
            case BOOSTER -> List.of(new MaterialAmount(material, 2 * eighth), new MaterialAmount(track.material.conductor, eighth),
                    new MaterialAmount(SLEEPERS, 2 * eighth), redstone);
            case DETECTOR -> List.of(new MaterialAmount(material, 3 * eighth), new MaterialAmount(SLEEPERS, eighth), redstone);
        };
    }

    /** Blocks by their name and damage value in the original. Slabs on the other five sides were blocks of their own. */
    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        COLORED.forEach((kind, blocks) -> items.put(kind.originalId(), byMeta(blocks)));
        SLABS.forEach((kind, slabs) -> IntStream.range(0, SIDES).forEach(side -> items.put(kind.originalId() + ".slab." + side, byMeta(slabs))));
        items.put(PATHS, Map.of(0, PATH.asItem()));
        items.put(RAILS + "road", Map.of(0, ROAD_STRIPE.asItem()));
        TRACKS.forEach(track -> items.put(RAILS + track.kind.original + track.material.original(), Map.of(0, track.block.asItem())));
        return items;
    }

    /** What was in the original's registry of machines, scaffolds and ropes included. */
    static Map<Integer, Item> byMachineId() {
        Map<Integer, Item> items = new HashMap<>();
        PANELS.forEach((id, panel) -> items.put(id, panel.get()));
        GTScaffolds.byId().forEach((id, block) -> items.put(id, block.asItem()));
        items.put(OWNED_FOAM_ID, OWNED_FOAM.asItem());
        return items;
    }

    private static Map<Integer, Item> byMeta(Map<DyeColor, ? extends DeferredBlock<?>> blocks) {
        Map<Integer, Item> items = new HashMap<>();
        blocks.forEach((color, block) -> items.put(BuildingKind.originalMeta(color), block.asItem()));
        return items;
    }

    private static <B extends Block> DeferredBlock<B> register(String path, Supplier<B> block) {
        DeferredBlock<B> registered = BLOCKS.register(path, block);
        ITEMS.registerSimpleBlockItem(registered);
        return registered;
    }

    private static DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> registerNumber(String name) {
        return COMPONENTS.registerComponentType(name, builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    }
}
