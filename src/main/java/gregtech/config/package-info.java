/**
 * The original's settings, as NeoForge configs with the original categories and keys. {@link gregtech.config.GTConfig} holds them.
 *
 * <h2>Files</h2>
 * <ul>
 * <li>{@code gregtech-startup.toml}: general settings that decide what exists, and those of {@code Recipes.cfg}
 * <li>{@code gregtech-worldgen.toml}: {@code WorldGenerationNew.cfg} and the large veins of the second world generation file
 * <li>{@code gregtech-materials.toml}: {@code Materials.cfg}, {@code OreProcessing.cfg} and the stack sizes of forms
 * <li>{@code gregtech-server.toml} in each world: what decides how it plays, sent to everybody who joins
 * <li>{@code gregtech-client.toml}: what one player sees
 * </ul>
 *
 * <h2>Left out</h2>
 * Settings that only mean something with other mods: everything in {@code ic2} and {@code compat}, {@code DisableIC2Ores},
 * {@code UseTFCAttackMultiplierWhenLoaded}, {@code AutoDetectPFAA}, {@code AutoDetectTFC}, {@code warnings_customoregen}, the
 * researches of Thaumcraft, {@code harderrecipes} (all for items of IndustrialCraft and BuildCraft), {@code disabledrecipes.quarry},
 * {@code Unification.cfg}, the ids of crops and enchantments, and generators of dimensions of other mods.
 *
 * <p>Settings that mean nothing today: logging, {@code disable_STDOUT}, {@code disable_STDERR}, {@code debug}, {@code news}, the
 * blending settings of the old renderer, {@code XP_Orb_Combining} (vanilla joins orbs itself now), {@code InventoryUnification} (each
 * material has one item, so there is nothing to unify without other mods), {@code ResetPlayerOwnershipOfGT6Blocks} and
 * {@code DisableGT6CraftingRecipesDEBUG}, which were for debugging, and the seasonal {@code april_fools} and {@code xmas_*}.
 *
 * <p>Settings whose keys no longer exist: {@code loot.<chest>.<item>} and the switches for each item in the machines of
 * {@code Recipes.cfg} ({@code smelting}, {@code maceration} and so on) are named after items of 1.7.10, and the export does not say which
 * treasure the original added. The durations of single recipes in {@code config/GregTech/Recipes} likewise.
 *
 * <p>Settings whose effect belongs to another part, with a named constant there or a request: {@code SkeletonsShootGTArrows},
 * {@code sound_tools}, {@code ChemTooltips}, {@code HiddenGTItems}, {@code HiddenGTPrefixes}, {@code HiddenGTFluidDisplay},
 * {@code blocks.crates.UseOverlayIcon}, {@code use3DCoins}, {@code FastLeafDecay}, {@code SlowLeafDecay}, {@code Tree_Growth_Time},
 * {@code OceanBlocksSpreadToAir} and the three {@code *FlowsOutFar}, {@code EasyU235Extraction}, {@code Enable1x1ReactorCore},
 * {@code WoodNeedsSawForCrafting}, {@code recipereplacements}, {@code storageblockcrafting}, {@code storageblockdecrafting} and the
 * recipes of single tools. The heights of oceans, rivers and swamps, the numbers of dungeons, and the streets and centre of the world,
 * which are off by default and do not exist yet, are not offered either.
 */
package gregtech.config;
