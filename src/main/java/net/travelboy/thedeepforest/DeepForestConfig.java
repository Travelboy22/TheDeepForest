package net.travelboy.thedeepforest;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The mod's settings for players and modpack makers, saved as config/the_deep_forest-common.toml.
 *
 * It is a COMMON config so that every value is already loaded when world generation starts (camps, bushes and
 * tulips read it while chunks generate) and so that it applies the same way in singleplayer and on a server.
 * Everything here is read on the server side only (portal travel, portal labels and world generation all run
 * there), so clients never need matching values.
 *
 * Other ways to customise the mod, documented in the README under "For modpack makers":
 * block tags the_deep_forest:portal_frame and the_deep_forest:portal_igniters, the camp loot table and camp
 * styles in data/the_deep_forest/worldgen/configured_feature/escape_cache.json, the fixed time in the dimension
 * type JSON, and the optional KubeJS events in compat/kubejs.
 */
public final class DeepForestConfig {
	public static final ModConfigSpec SPEC;

	// portals
	public static final ModConfigSpec.IntValue CORRUPTION_TICKS_PER_STAGE;
	public static final ModConfigSpec.IntValue PORTAL_CHARGE_TICKS;
	public static final ModConfigSpec.IntValue PORTAL_COOLDOWN_TICKS;
	public static final ModConfigSpec.IntValue SEARCH_RADIUS_OVERWORLD;
	public static final ModConfigSpec.IntValue SEARCH_RADIUS_NETHER;
	public static final ModConfigSpec.IntValue SEARCH_RADIUS_DEEP_FOREST;
	// portal signs
	public static final ModConfigSpec.IntValue NATURAL_LINK_RANGE;
	public static final ModConfigSpec.IntValue ADMIN_LINK_RANGE;
	public static final ModConfigSpec.IntValue ADMIN_PERMISSION_LEVEL;
	public static final ModConfigSpec.BooleanValue CREATIVE_IS_ADMIN;
	public static final ModConfigSpec.DoubleValue SIGN_LABEL_SCALE;
	public static final ModConfigSpec.DoubleValue SIDE_LABEL_SCALE;
	// dimension
	public static final ModConfigSpec.BooleanValue BLOCK_MOB_SPAWNS;
	// world generation
	public static final ModConfigSpec.BooleanValue GENERATE_CAMPS;
	public static final ModConfigSpec.IntValue CAMP_REGION_SIZE;
	public static final ModConfigSpec.IntValue CAMP_SPREAD;
	public static final ModConfigSpec.IntValue BUSH_RARITY;
	public static final ModConfigSpec.IntValue BLACK_TULIP_RARITY;

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();

		b.comment("Deep Forest portals: lighting, charging up and arriving").push("portals");
		CORRUPTION_TICKS_PER_STAGE = b.comment("How long the obsidian takes to corrupt into a portal, in ticks per stage (20 ticks = 1 second).",
				"The animation has 8 stages, so the total time is 8 times this value. Default 10 (4 seconds).")
				.defineInRange("corruptionTicksPerStage", 10, 1, 1200);
		PORTAL_CHARGE_TICKS = b.comment("How long a player has to stand in a portal before travelling, in ticks.",
				"-1 uses the vanilla game rules for Nether portals (playersNetherPortalDefaultDelay, 80 ticks, and playersNetherPortalCreativeDelay in creative).",
				"Other entities always travel at once. Default -1.")
				.defineInRange("chargeTicks", -1, -1, 72000);
		PORTAL_COOLDOWN_TICKS = b.comment("Cooldown after travelling before the same entity can use a portal again, in ticks.",
				"-1 keeps the vanilla cooldown (10 ticks for players, 300 for other entities). Default -1.")
				.defineInRange("cooldownTicks", -1, -1, 72000);
		SEARCH_RADIUS_OVERWORLD = b.comment("When arriving in the Overworld without a remembered or linked portal, how far around the matching spot to look",
				"for an existing portal before building a new one, in Overworld blocks. Default 128.")
				.defineInRange("searchRadiusOverworld", 128, 1, 1024);
		SEARCH_RADIUS_NETHER = b.comment("The same search radius for arrivals in the Nether, in Nether blocks. Default 16.")
				.defineInRange("searchRadiusNether", 16, 1, 1024);
		SEARCH_RADIUS_DEEP_FOREST = b.comment("The same search radius for arrivals in the Deep Forest, in Deep Forest blocks. Default 16.")
				.defineInRange("searchRadiusDeepForest", 16, 1, 1024);
		b.pop();

		b.comment("Portal Signs: linking range and the floating labels").push("signs");
		NATURAL_LINK_RANGE = b.comment("How far away a portal can be and still show up in a Portal Sign's link list, for everyone.",
				"Measured in Deep Forest blocks around the spot the portal leads to; it is multiplied by 64 for the Overworld and by 8 for the Nether.",
				"Default 16 (1024 Overworld blocks, 128 Nether blocks).")
				.defineInRange("naturalLinkRange", 16, 1, 4096);
		ADMIN_LINK_RANGE = b.comment("The wider link range offered to admins (see adminPermissionLevel and creativeIsAdmin), in Deep Forest blocks.",
				"Default 64 (4096 Overworld blocks, 512 Nether blocks).")
				.defineInRange("adminLinkRange", 64, 1, 4096);
		ADMIN_PERMISSION_LEVEL = b.comment("Permission level a player needs for the admin link range (2 = operator). Default 2.")
				.defineInRange("adminPermissionLevel", 2, 0, 4);
		CREATIVE_IS_ADMIN = b.comment("Whether players in creative mode also get the admin link range. Default true.")
				.define("creativeIsAdmin", true);
		SIGN_LABEL_SCALE = b.comment("Size of the text floating on a Portal Sign (name, destination and partner). Default 0.33.",
				"Larger values wrap the text into narrower lines so it still fits the plaque. Applies when a label is next rebuilt.")
				.defineInRange("signLabelScale", 0.33, 0.1, 1.0);
		SIDE_LABEL_SCALE = b.comment("Size of the \"Overworld\" / \"Nether\" labels on the two sides of a two-sided portal. Default 0.5.")
				.defineInRange("sideLabelScale", 0.5, 0.1, 2.0);
		b.pop();

		b.comment("The Deep Forest dimension.",
				"The fixed time of day (always midnight) is not set here: it is \"fixed_time\" in",
				"data/the_deep_forest/dimension_type/the_deep_forest_dimension.json, which a datapack can override.").push("dimension");
		BLOCK_MOB_SPAWNS = b.comment("Stop all natural mob spawning in the Deep Forest, including spawns other mods add to every biome.",
				"Turn off to let modpacks add mobs with biome modifiers. Spawners, spawn eggs and commands always work. Default true.")
				.define("blockMobSpawns", true);
		b.pop();

		b.comment("World generation in the Deep Forest. Changes only affect chunks generated afterwards;",
				"changing the camp grid also moves where camps would be in chunks not generated yet.").push("worldgen");
		GENERATE_CAMPS = b.comment("Whether escape camps generate at all. Default true.")
				.define("generateCamps", true);
		CAMP_REGION_SIZE = b.comment("The world is split into square regions of this many chunks and each region gets one camp. Default 16 (256 blocks).")
				.defineInRange("campRegionSize", 16, 2, 256);
		CAMP_SPREAD = b.comment("The camp's chunk is picked at random within the first campSpread x campSpread chunks of its region,",
				"so regionSize minus spread is the smallest gap in chunks between camps. Capped at campRegionSize. Default 12.")
				.defineInRange("campSpread", 12, 1, 256);
		BUSH_RARITY = b.comment("Deepwood bushes: one patch of bushes in 1 out of this many chunks. 0 turns bushes off. Default 3.")
				.defineInRange("bushRarity", 3, 0, 10000);
		BLACK_TULIP_RARITY = b.comment("Black tulips: one patch of tulips in 1 out of this many chunks. 0 turns tulips off. Default 120.")
				.defineInRange("blackTulipRarity", 120, 0, 10000);
		b.pop();

		SPEC = b.build();
	}

	private DeepForestConfig() {
	}

	/** The camp spread, never larger than the region. */
	public static int campSpread() {
		return Math.min(CAMP_SPREAD.get(), CAMP_REGION_SIZE.get());
	}
}
