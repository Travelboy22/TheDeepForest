package net.travelboy.thedeepforest.custom;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;

import java.util.Optional;
import java.util.Map;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.ArrayList;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;

/**
 * Every Deep Forest portal in the world (keyed by dimension + bottom portal block), with its name,
 * the Overworld/Nether toggle (only used by portals inside the Deep Forest) and an optional one-way link.
 * Saved with the world in data/the_deep_forest_portals.dat.
 */
public class PortalRegistry extends SavedData {
	public static final int MAX_NAME_LENGTH = 32;

	public static final class Entry {
		public final String dim;
		public final BlockPos pos;
		public String name;
		public boolean toNether;
		public Optional<String> linkDim;
		public Optional<BlockPos> linkPos;
		/**
		 * Travel partners, one per dimension: the portal this one was first connected to by walking through (like a
		 * Nether portal pair). Overworld/Nether portals have at most one (in the Deep Forest); a Deep Forest portal can
		 * have one in the Overworld AND one in the Nether.
		 */
		public final Map<String, BlockPos> pairs;

		public Entry(String dim, BlockPos pos, String name, boolean toNether, Optional<String> linkDim, Optional<BlockPos> linkPos, Map<String, BlockPos> pairs) {
			this.dim = dim;
			this.pos = pos.immutable();
			this.name = name;
			this.toNether = toNether;
			this.linkDim = linkDim;
			this.linkPos = linkPos;
			this.pairs = new java.util.HashMap<>(pairs);
		}

		public Optional<BlockPos> pairIn(String otherDim) {
			return Optional.ofNullable(pairs.get(otherDim));
		}

		public boolean isPairedWith(String otherDim, BlockPos otherPos) {
			return otherPos.equals(pairs.get(otherDim));
		}

		public boolean hasLink() {
			return linkDim.isPresent() && linkPos.isPresent();
		}

		public void clearLink() {
			linkDim = Optional.empty();
			linkPos = Optional.empty();
		}

		public String displayName() {
			return name == null || name.isBlank() ? "Unnamed portal" : name;
		}

		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("dim").forGetter(e -> e.dim),
				BlockPos.CODEC.fieldOf("pos").forGetter(e -> e.pos),
				Codec.STRING.optionalFieldOf("name", "").forGetter(e -> e.name),
				Codec.BOOL.optionalFieldOf("to_nether", false).forGetter(e -> e.toNether),
				Codec.STRING.optionalFieldOf("link_dim").forGetter(e -> e.linkDim),
				BlockPos.CODEC.optionalFieldOf("link_pos").forGetter(e -> e.linkPos),
				Codec.unboundedMap(Codec.STRING, BlockPos.CODEC).optionalFieldOf("pairs", Map.of()).forGetter(e -> e.pairs)
		).apply(i, Entry::new));
	}

	private final Map<String, Entry> entries = new LinkedHashMap<>();

	public PortalRegistry() {
	}

	private PortalRegistry(List<Entry> list) {
		for (Entry e : list)
			entries.put(key(e.dim, e.pos), e);
	}

	public static final Codec<PortalRegistry> CODEC = Entry.CODEC.listOf().fieldOf("portals").codec()
			.xmap(PortalRegistry::new, r -> new ArrayList<>(r.entries.values()));

	public static final SavedData.Factory<PortalRegistry> FACTORY = new SavedData.Factory<>(PortalRegistry::new, PortalRegistry::load);

	private static PortalRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
		return CODEC.parse(NbtOps.INSTANCE, tag).resultOrPartial(err -> net.travelboy.thedeepforest.TheDeepForestMod.LOGGER.error("Couldn't load Deep Forest portals: {}", err)).orElseGet(PortalRegistry::new);
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		CODEC.encodeStart(NbtOps.INSTANCE, this).result().ifPresent(t -> {
			if (t instanceof CompoundTag c)
				tag.merge(c);
		});
		return tag;
	}

	/** Saved with the world in data/the_deep_forest_portals.dat (kept in the overworld's data storage). */
	public static PortalRegistry get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "the_deep_forest_portals");
	}

	private static String key(String dim, BlockPos pos) {
		return dim + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
	}

	public Optional<Entry> find(String dim, BlockPos pos) {
		return Optional.ofNullable(entries.get(key(dim, pos)));
	}

	/** Returns the entry for this portal, creating an unnamed one if it isn't known yet. */
	public Entry ensure(String dim, BlockPos pos) {
		return entries.computeIfAbsent(key(dim, pos), k -> {
			setDirty();
			return new Entry(dim, pos, "", false, Optional.empty(), Optional.empty(), Map.of());
		});
	}

	public void remove(String dim, BlockPos pos) {
		if (entries.remove(key(dim, pos)) != null) {
			for (Entry e : entries.values())
				if (e.isPairedWith(dim, pos))
					e.pairs.remove(dim); // its travel partner is gone
			setDirty();
		}
	}

	/** Portals in a dimension within a square radius of center, closest first. */
	public List<Entry> nearby(String dim, BlockPos center, int radius) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : entries.values()) {
			if (e.dim.equals(dim) && Math.abs(e.pos.getX() - center.getX()) <= radius && Math.abs(e.pos.getZ() - center.getZ()) <= radius)
				out.add(e);
		}
		out.sort(Comparator.comparingDouble(e -> horizontalDistSqr(e.pos, center)));
		return out;
	}

	/** Portals that travel to the given portal: it's their travel partner or their linked portal. */
	public List<Entry> pointingAt(String dim, BlockPos pos) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : entries.values())
			if (e.isPairedWith(dim, pos) || (e.hasLink() && e.linkDim.get().equals(dim) && e.linkPos.get().equals(pos)))
				out.add(e);
		return out;
	}

	/** Portals whose travel partner is the given portal. */
	public List<Entry> pairedWith(String dim, BlockPos pos) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : entries.values())
			if (e.isPairedWith(dim, pos))
				out.add(e);
		return out;
	}

	public static double horizontalDistSqr(BlockPos a, BlockPos b) {
		double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz;
	}
}
