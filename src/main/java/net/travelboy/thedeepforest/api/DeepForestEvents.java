package net.travelboy.thedeepforest.api;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Hooks into the mod's key moments, for integrations. The optional KubeJS plugin (compat/kubejs) registers a
 * {@link Listener} that turns these into script events; other mods can register their own. Nothing here depends
 * on KubeJS, so the mod runs the same without it.
 *
 * Each hook passes a small mutable event object: listeners read it, may change the parts that have setters, and
 * may cancel it. Listeners run in the order they were registered and all of them see each event, even a cancelled one.
 */
public final class DeepForestEvents {
	private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

	private DeepForestEvents() {
	}

	public static void register(Listener listener) {
		LISTENERS.add(listener);
	}

	/** Implement the methods you need; all of them do nothing by default. */
	public interface Listener {
		/** Igniter blocks (obsidian) filled a valid frame and are about to corrupt into a portal. Server thread. */
		default void portalLit(PortalLit event) {
		}

		/** An entity is about to travel through a portal; the destination is already worked out. Server thread. */
		default void portalTravel(PortalTravel event) {
		}

		/**
		 * An escape camp is about to be built. This runs during world generation, which can be on a worker thread:
		 * only use the event's own data and the given level, never other chunks or the main game state.
		 */
		default void campGenerate(CampGenerate event) {
		}
	}

	/** Base for the events: a cancel flag. */
	public abstract static class Cancellable {
		private boolean cancelled;

		public boolean isCancelled() {
			return cancelled;
		}

		public void setCancelled(boolean cancelled) {
			this.cancelled = cancelled;
		}
	}

	// ------------------------------------------------------------------ portal lit

	/** Cancel to keep the igniter blocks as they are (no portal). */
	public static final class PortalLit extends Cancellable {
		private final ServerLevel level;
		private final BlockPos bottom;
		private final Direction.Axis axis;
		@Nullable
		private final Entity placer;

		public PortalLit(ServerLevel level, BlockPos bottom, Direction.Axis axis, @Nullable Entity placer) {
			this.level = level;
			this.bottom = bottom;
			this.axis = axis;
			this.placer = placer;
		}

		public ServerLevel getLevel() {
			return level;
		}

		/** The lower of the two portal blocks. */
		public BlockPos getPos() {
			return bottom;
		}

		/** "x" or "z": the direction the portal runs along. */
		public Direction.Axis getAxis() {
			return axis;
		}

		/** The entity that placed the last igniter block, if any. */
		@Nullable
		public Entity getEntity() {
			return placer;
		}
	}

	public static boolean firePortalLit(ServerLevel level, BlockPos bottom, Direction.Axis axis, @Nullable Entity placer) {
		if (LISTENERS.isEmpty())
			return true;
		PortalLit event = new PortalLit(level, bottom, axis, placer);
		for (Listener l : LISTENERS)
			l.portalLit(event);
		return !event.isCancelled();
	}

	// ------------------------------------------------------------------ portal travel

	/**
	 * An entity going through a portal. The destination can be changed to any loaded dimension and position, or
	 * the trip cancelled (the entity stays where it is and gets the usual portal cooldown). When the mod had to
	 * build a new portal on the other side, it already exists by the time this event fires.
	 */
	public static final class PortalTravel extends Cancellable {
		private final Entity entity;
		private final ServerLevel fromLevel;
		private final BlockPos fromPortal;
		private ServerLevel toLevel;
		private Vec3 toPos;
		@Nullable
		private BlockPos toPortal;
		private boolean changed;

		public PortalTravel(Entity entity, ServerLevel fromLevel, BlockPos fromPortal, ServerLevel toLevel, Vec3 toPos, @Nullable BlockPos toPortal) {
			this.entity = entity;
			this.fromLevel = fromLevel;
			this.fromPortal = fromPortal;
			this.toLevel = toLevel;
			this.toPos = toPos;
			this.toPortal = toPortal;
		}

		public Entity getEntity() {
			return entity;
		}

		public ServerLevel getFromLevel() {
			return fromLevel;
		}

		/** Bottom block of the portal the entity is in. */
		public BlockPos getFromPortal() {
			return fromPortal;
		}

		public ServerLevel getToLevel() {
			return toLevel;
		}

		public Vec3 getToPos() {
			return toPos;
		}

		/** Bottom block of the portal the entity will come out of, or null after the destination was changed. */
		@Nullable
		public BlockPos getToPortal() {
			return toPortal;
		}

		/** Send the entity somewhere else: a loaded dimension and the exact position to arrive at. Returns false if the dimension isn't loaded. */
		public boolean setDestination(ResourceKey<Level> dimension, Vec3 pos) {
			ServerLevel level = fromLevel.getServer().getLevel(dimension);
			if (level == null)
				return false;
			toLevel = level;
			toPos = pos;
			toPortal = null;
			changed = true;
			return true;
		}

		public boolean isChanged() {
			return changed;
		}
	}

	/** Returns the event after all listeners have seen it, or null when nobody listens (the common case). */
	@Nullable
	public static PortalTravel firePortalTravel(Entity entity, ServerLevel fromLevel, BlockPos fromPortal, ServerLevel toLevel, Vec3 toPos, @Nullable BlockPos toPortal) {
		if (LISTENERS.isEmpty())
			return null;
		PortalTravel event = new PortalTravel(entity, fromLevel, fromPortal, toLevel, toPos, toPortal);
		for (Listener l : LISTENERS)
			l.portalTravel(event);
		return event;
	}

	// ------------------------------------------------------------------ camp generating

	/** An escape camp about to be built. The style and the chest's loot table can be changed; cancel to build nothing. */
	public static final class CampGenerate extends Cancellable {
		private final WorldGenLevel level;
		private final BlockPos pos;
		private final List<String> enabledStyles;
		private String style;
		private ResourceKey<LootTable> lootTable;

		public CampGenerate(WorldGenLevel level, BlockPos pos, List<String> enabledStyles, String style, ResourceKey<LootTable> lootTable) {
			this.level = level;
			this.pos = pos;
			this.enabledStyles = enabledStyles;
			this.style = style;
			this.lootTable = lootTable;
		}

		public WorldGenLevel getLevel() {
			return level;
		}

		/** The camp's floor centre. */
		public BlockPos getPos() {
			return pos;
		}

		/** Styles enabled in the camp feature's JSON (the one picked is one of these). */
		public List<String> getEnabledStyles() {
			return enabledStyles;
		}

		public String getStyle() {
			return style;
		}

		/** Any of the ten style names, even one disabled in the JSON; unknown names are ignored. */
		public void setStyle(String style) {
			if (style != null && CampStyles.ALL.contains(style))
				this.style = style;
		}

		public ResourceKey<LootTable> getLootTable() {
			return lootTable;
		}

		public void setLootTable(ResourceKey<LootTable> lootTable) {
			if (lootTable != null)
				this.lootTable = lootTable;
		}
	}

	@Nullable
	public static CampGenerate fireCampGenerate(WorldGenLevel level, BlockPos pos, List<String> enabledStyles, String style, ResourceKey<LootTable> lootTable) {
		if (LISTENERS.isEmpty())
			return null;
		CampGenerate event = new CampGenerate(level, pos, enabledStyles, style, lootTable);
		for (Listener l : LISTENERS)
			l.campGenerate(event);
		return event;
	}

	/** The ten camp style names, as used in escape_cache.json and the camp event. */
	public static final class CampStyles {
		public static final List<String> ALL = List.of("pavilion", "cabin", "ruined_cabin", "lean_to", "stone_hut", "campfire", "platform", "tent", "hollow_log", "wayshrine");

		private CampStyles() {
		}
	}
}
