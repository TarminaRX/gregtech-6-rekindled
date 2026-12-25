package gregexport.reactor;

import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.data.CS;
import gregapi.fluid.FluidTankGT;
import gregapi.tileentity.ITileEntityServerTickPost;
import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import sun.misc.Unsafe;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Writes reactor-samples.json.gz: random groups of reactor cores with random rods and coolants, and what the original's
 * own code makes of them in every tick.
 *
 * <p>The cores know their neighbours but stand in no real world. Pipes are left out: where a sample says "flowing", its
 * coolant is filled up and the hot one is taken away before each tick.
 */
public final class ReactorSamples {
	private ReactorSamples() {}

	private static final int SAMPLES = 90, TICKS = 210, MAXIMUM_CORES = 4;
	private static final int[] FUEL = {9210, 9219, 9220, 9221, 9222, 9229, 9230, 9231, 9232, 9233, 9239, 9240, 9241, 9249, 9250, 9260, 9261}, STRONG_FUEL = {9233, 9241, 9249, 9260, 9261};
	private static final int[] BREEDERS = {9410, 9420, 9430, 9440}, OTHERS = {9201, 9202, 9203, 9204, 9321, 9411, 9431};
	private static final String[] COOLANTS = {"ic2coolant", "ic2distilledwater", "molten.tin", "molten.sodium", "semiheavywater", "heavywater",
		"tritiatedwater", "molten.lithiumchloride", "carbondioxide", "helium", "thoriumsalt"};
	private static final String DURABILITY = "gt.durability", MODERATED = "gt.nuclear.mod", WAS_MODERATED = "gt.nuclear.mod.o";

	/** Nothing but reactors, and nobody to irradiate. */
	private static final class ReactorWorld extends World {
		private List<Reactor> reactors;

		private ReactorWorld() {
			super(null, null, (net.minecraft.world.WorldSettings)null, null, null);
		}

		@Override
		public TileEntity func_147438_o(int x, int y, int z) {
			for (Reactor reactor : reactors) if (reactor.block.field_145851_c == x && reactor.block.field_145849_e == z) return reactor.block;
			return null;
		}

		@Override
		public Block func_147439_a(int x, int y, int z) {
			return Block.func_149729_e(0);
		}

		@Override
		public boolean func_72899_e(int x, int y, int z) {
			return true;
		}

		@Override
		protected IChunkProvider func_72970_h() {
			return null;
		}

		@Override
		protected int func_152379_p() {
			return 0;
		}

		@Override
		public Entity func_73045_a(int id) {
			return null;
		}
	}

	/** Reaches into a core. Its class cannot be named here, because it mentions interfaces of other mods. */
	private static final class Reactor {
		final boolean large;
		final TileEntity block;

		Reactor(boolean large, World world, int x, int z) {
			this.large = large;
			block = MultiTileEntityRegistry.getRegistry("gt.multitileentity").getNewTileEntity(large ? 9200 : 9300);
			// Only now, or it would join the list of what ticks.
			block.func_145834_a(world);
			block.field_145851_c = x;
			block.field_145849_e = z;
		}

		private Field field(String name) throws ReflectiveOperationException {
			return block.getClass().getField(name);
		}

		Object get(String name) {
			try {
				return field(name).get(block);
			} catch (ReflectiveOperationException error) {
				throw new IllegalStateException("Cannot read " + name, error);
			}
		}

		void set(String name, Object value) {
			try {
				field(name).set(block, value);
			} catch (ReflectiveOperationException error) {
				throw new IllegalStateException("Cannot change " + name, error);
			}
		}

		boolean isStopped() {
			return (Boolean)get("mStopped");
		}

		FluidTankGT[] tanks() {
			return (FluidTankGT[])get("mTanks");
		}

		int slots() {
			return large ? 4 : 1;
		}

		ItemStack slot(int slot) {
			return ((IInventory)block).func_70301_a(slot);
		}

		void setSlot(int slot, ItemStack rod) {
			((IInventory)block).func_70299_a(slot, rod);
		}

		void tick(boolean first) {
			((ITileEntityServerTickPost)block).onServerTickPost(first);
		}
	}

	public static void export(OutputFolder output) throws IOException {
		long time = CS.SERVER_TIME;
		List<Json.Fields> samples = new ArrayList<>();
		for (int seed = 0; seed < SAMPLES; seed++) samples.add(sample(new Random(seed), seed));
		CS.SERVER_TIME = time;
		output.writeArray("reactor-samples.json.gz", samples);
	}

	private static Json.Fields sample(Random random, int seed) {
		ReactorWorld world = emptyWorld();
		boolean flowing = seed % 3 != 2, strong = seed % 2 == 0;
		int coolant = seed % COOLANTS.length, start = 1000 + random.nextInt(20);
		List<Reactor> cores = world.reactors;
		List<Json.Fields> described = new ArrayList<>();
		int count = 1 + random.nextInt(MAXIMUM_CORES);
		for (int i = 0; i < count; i++) {
			// Two by two, so that the cores of the first row touch each other and those of the second.
			boolean large = random.nextInt(4) != 0;
			// Some groups mix coolants.
			String fluid = COOLANTS[random.nextInt(5) == 0 ? random.nextInt(COOLANTS.length) : coolant];
			int amount = random.nextInt(10) == 0 ? 0 : 1 + random.nextInt(random.nextBoolean() ? 64000 : 2000);
			Reactor core = new Reactor(large, world, i % 2, i / 2);
			core.set("mStopped", random.nextInt(12) == 0);
			if (large && random.nextInt(5) == 0) core.set("mMode", (byte)random.nextInt(16));
			if (amount > 0) core.tanks()[0].setFluid(new FluidStack(FluidRegistry.getFluid(fluid), amount));
			List<Json.Fields> rods = new ArrayList<>();
			for (int slot = 0; slot < core.slots(); slot++) {
				ItemStack rod = rod(random, strong);
				core.setSlot(slot, rod);
				rods.add(rod == null ? null : describe(rod));
			}
			cores.add(core);
			described.add(Json.fields().with("x", i % 2).with("z", i / 2).with("size", large ? 2 : 1).with("stopped", core.isStopped())
				.with("mode", core.get("mMode")).with("coolant", fluid).with("amount", amount).with("rods", rods));
		}
		List<Json.Fields> changes = new ArrayList<>();
		List<String> ticks = new ArrayList<>();
		for (int tick = 0; tick < TICKS; tick++) {
			CS.SERVER_TIME = start + tick;
			if (random.nextInt(70) == 0) changes.add(change(random, cores, tick));
			if (flowing) for (int i = 0; i < count; i++) {
				FluidTankGT[] tanks = cores.get(i).tanks();
				tanks[0].setFluid(new FluidStack(FluidRegistry.getFluid((String)described.get(i).get("coolant")), 64000));
				tanks[1].setEmpty();
			}
			for (Reactor core : cores) core.tick(true);
			for (Reactor core : cores) core.tick(false);
			StringBuilder state = new StringBuilder();
			for (Reactor core : cores) state.append(state.length() == 0 ? "" : " | ").append(stateOf(core));
			ticks.add(state.toString());
		}
		return Json.fields().with("start", start).with("flowing", flowing).with("cores", described).with("changes", changes).with("ticks", ticks);
	}

	/** Something that a player, a cover or a hopper could do between two ticks. */
	private static Json.Fields change(Random random, List<Reactor> cores, int tick) {
		int index = random.nextInt(cores.size());
		Reactor core = cores.get(index);
		Json.Fields change = Json.fields().with("tick", tick).with("core", index);
		switch (random.nextInt(3)) {
			case 0:
				core.set("mStopped", !core.isStopped());
				return change.with("stopped", core.isStopped());
			case 1:
				if (!core.large) return change;
				core.set("mMode", (byte)random.nextInt(16));
				return change.with("mode", core.get("mMode"));
			default:
				int slot = random.nextInt(core.slots());
				ItemStack rod = rod(random, false);
				core.setSlot(slot, rod);
				return change.with("slot", slot).with("rod", rod == null ? null : describe(rod));
		}
	}

	/** Many are nearly used up, so that something happens. */
	private static ItemStack rod(Random random, boolean strong) {
		int kind = random.nextInt(20);
		if (kind == 0) return null;
		int[] group = kind < 12 ? strong ? STRONG_FUEL : FUEL : kind < 16 ? BREEDERS : OTHERS;
		ItemStack rod = MultiTileEntityRegistry.getRegistry("gt.multitileentity").getItem(group[random.nextInt(group.length)]);
		if (group != OTHERS && random.nextInt(3) == 0) {
			NBTTagCompound tag = rod.field_77990_d;
			tag.func_74772_a(DURABILITY, 1 + random.nextInt(group == BREEDERS ? 3000 : 60000));
		}
		return rod;
	}

	private static Json.Fields describe(ItemStack rod) {
		return Json.fields().with("id", rod.func_77960_j()).with("durability", rod.field_77990_d == null ? 0 : rod.field_77990_d.func_74763_f(DURABILITY));
	}

	/** Neutrons now and before, energy, energy of the last tick, whether it runs, both tanks, and all rods with durability and moderation. */
	private static String stateOf(Reactor core) {
		StringBuilder state = new StringBuilder();
		for (int neutrons : (int[])core.get("mNeutronCounts")) state.append(neutrons).append(' ');
		for (int neutrons : (int[])core.get("oNeutronCounts")) state.append(neutrons).append(' ');
		state.append(core.get("mEnergy")).append(' ').append(core.get("oEnergy")).append(' ').append((Boolean)core.get("mRunning") ? 1 : 0);
		for (FluidTankGT tank : core.tanks()) state.append(' ').append(tank.amount() == 0 ? "-" : tank.name()).append(' ').append(tank.amount());
		for (int slot = 0; slot < (core.slots()); slot++) {
			ItemStack rod = core.slot(slot);
			if (rod == null) {
				state.append(" -");
				continue;
			}
			NBTTagCompound tag = rod.field_77990_d == null ? new NBTTagCompound() : rod.field_77990_d;
			state.append(' ').append(rod.func_77960_j()).append(':').append(tag.func_74763_f(DURABILITY)).append(':').append(tag.func_74765_d(MODERATED)).append(':').append(tag.func_74765_d(WAS_MODERATED));
		}
		return state.toString();
	}

	private static ReactorWorld emptyWorld() {
		try {
			Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
			unsafe.setAccessible(true);
			ReactorWorld world = (ReactorWorld)((Unsafe)unsafe.get(null)).allocateInstance(ReactorWorld.class);
			world.reactors = new ArrayList<>();
			for (String list : new String[] {"field_72996_f", "field_73010_i"}) {
				Field field = World.class.getDeclaredField(list);
				field.setAccessible(true);
				field.set(world, new ArrayList<>());
			}
			return world;
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot create a world", error);
		}
	}
}
