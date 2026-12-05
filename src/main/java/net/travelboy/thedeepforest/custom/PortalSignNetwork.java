package net.travelboy.thedeepforest.custom;

import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;
import net.travelboy.thedeepforest.block.DeepForestPortalBlock;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.BlockPos;

import java.util.Optional;
import java.util.List;
import java.util.ArrayList;

/**
 * Server side of the Portal Sign: builds the data the sign screen shows, and applies the player's
 * rename / toggle / link / unlink actions (all re-validated on the server).
 *
 * Packet flow: right-clicking a Portal Sign sends {@link OpenSign} (server to client) with the portal's details and
 * the portals it may link to; each button press sends {@link SignAction} (client to server); the server applies it
 * and answers with a fresh OpenSign marked "refresh", which only updates a screen that is already open.
 * Link ranges come from the config (naturalLinkRange, adminLinkRange) and are sent along so the screen can explain them.
 */
public final class PortalSignNetwork {
	public static final int MAX_CANDIDATES = 96; // the list scrolls, so this only bounds packet size
	private static final double MAX_USE_DIST_SQR = 10 * 10;

	private PortalSignNetwork() {
	}

	// ------------------------------------------------------------------ payloads

	/** A portal the player can link to (always in a different dimension). */
	public record Candidate(String dim, BlockPos pos, String name, int distance) {
	}

	/** Server -> client: open (or refresh) the sign screen for one portal. */
	/** refresh = true when this is the server's answer to an action (only updates an already-open screen). */
	/** candidates = natural-range list (everyone); overrideCandidates = wide-range list (creative/operators only, else empty). */
	/** splitSides: this Deep Forest portal has partners in both dimensions and a sign, so its two sides lead to different places. */
	/** naturalRange / wideRange: the configured link ranges in Deep Forest blocks, only used for the screen's help text. */
	public record OpenSign(String dim, BlockPos portal, String name, boolean deepForestSide, boolean toNether, boolean splitSides, String partnersText, String linkText, boolean canOverride, boolean refresh,
			int naturalRange, int wideRange, List<Candidate> candidates, List<Candidate> overrideCandidates) implements CustomPacketPayload {
		public static final Type<OpenSign> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("the_deep_forest", "open_portal_sign"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenSign> CODEC = StreamCodec.of((buf, p) -> p.write(buf), OpenSign::read);

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeUtf(dim);
			buf.writeBlockPos(portal);
			buf.writeUtf(name, 64);
			buf.writeBoolean(deepForestSide);
			buf.writeBoolean(toNether);
			buf.writeBoolean(splitSides);
			buf.writeUtf(partnersText, 256);
			buf.writeUtf(linkText, 256);
			buf.writeBoolean(canOverride);
			buf.writeBoolean(refresh);
			buf.writeVarInt(naturalRange);
			buf.writeVarInt(wideRange);
			writeList(buf, candidates);
			writeList(buf, overrideCandidates);
		}

		private static void writeList(RegistryFriendlyByteBuf buf, List<Candidate> list) {
			// must match readList's cap exactly, otherwise the client would misread the rest of the packet
			int n = Math.min(list.size(), MAX_CANDIDATES);
			buf.writeVarInt(n);
			for (Candidate c : list.subList(0, n)) {
				buf.writeUtf(c.dim());
				buf.writeBlockPos(c.pos());
				buf.writeUtf(c.name(), 64);
				buf.writeVarInt(c.distance());
			}
		}

		private static List<Candidate> readList(RegistryFriendlyByteBuf buf) {
			int n = buf.readVarInt();
			if (n < 0 || n > MAX_CANDIDATES)
				throw new io.netty.handler.codec.DecoderException("Too many portal candidates: " + n);
			List<Candidate> list = new ArrayList<>(n);
			for (int i = 0; i < n; i++)
				list.add(new Candidate(buf.readUtf(), buf.readBlockPos(), buf.readUtf(64), buf.readVarInt()));
			return list;
		}

		private static OpenSign read(RegistryFriendlyByteBuf buf) {
			String dim = buf.readUtf();
			BlockPos portal = buf.readBlockPos();
			String name = buf.readUtf(64);
			boolean df = buf.readBoolean();
			boolean toNether = buf.readBoolean();
			boolean split = buf.readBoolean();
			String partnersText = buf.readUtf(256);
			String link = buf.readUtf(256);
			boolean canOverride = buf.readBoolean();
			boolean refresh = buf.readBoolean();
			int naturalRange = buf.readVarInt();
			int wideRange = buf.readVarInt();
			List<Candidate> natural = readList(buf);
			List<Candidate> wide = readList(buf);
			return new OpenSign(dim, portal, name, df, toNether, split, partnersText, link, canOverride, refresh, naturalRange, wideRange, natural, wide);
		}

		@Override
		public Type<OpenSign> type() {
			return TYPE;
		}
	}

	public static final int ACTION_RENAME = 0, ACTION_TOGGLE = 1, ACTION_LINK = 2, ACTION_UNLINK = 3;

	/** Client -> server: something the player clicked on the sign screen. */
	public record SignAction(BlockPos portal, int action, String text, String targetDim, BlockPos target) implements CustomPacketPayload {
		public static final Type<SignAction> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("the_deep_forest", "portal_sign_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SignAction> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBlockPos(p.portal());
			buf.writeVarInt(p.action());
			buf.writeUtf(p.text(), 64);
			buf.writeUtf(p.targetDim());
			buf.writeBlockPos(p.target());
		}, buf -> new SignAction(buf.readBlockPos(), buf.readVarInt(), buf.readUtf(64), buf.readUtf(), buf.readBlockPos()));

		@Override
		public Type<SignAction> type() {
			return TYPE;
		}
	}

	// ------------------------------------------------------------------ server logic

	public static String dimLabel(String dimId) {
		return switch (dimId) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "Nether";
			case "the_deep_forest:the_deep_forest_dimension" -> "Deep Forest";
			default -> dimId;
		};
	}

	/**
	 * How far around a portal's matching spot to list portals (in the target dimension's blocks).
	 * The range is configured in Deep Forest blocks (naturalLinkRange for everyone, default 16; adminLinkRange for
	 * admins, default 64) and scaled for the target: x64 for the Overworld, x8 for the Nether. So by default a portal
	 * counts as nearby within 16 Deep Forest blocks = 1024 Overworld blocks = 128 Nether blocks, in both directions.
	 */
	public static int listRadius(ResourceKey<Level> target, boolean wide) {
		int range = wide ? net.travelboy.thedeepforest.DeepForestConfig.ADMIN_LINK_RANGE.get() : net.travelboy.thedeepforest.DeepForestConfig.NATURAL_LINK_RANGE.get();
		int scale = target == Level.OVERWORLD ? 64 : target == Level.NETHER ? 8 : 1;
		return (int) Math.min(30_000_000L, (long) range * scale);
	}

	/** Nearby portals in the dimension(s) this portal can lead to, around where it would normally come out. */
	public static List<Candidate> candidates(ServerLevel level, BlockPos bottom, boolean wide) {
		MinecraftServer server = level.getServer();
		PortalRegistry registry = PortalRegistry.get(server);
		boolean deepForestSide = level.dimension() == DeepForestPortalBlock.DEEP_FOREST;
		List<ResourceKey<Level>> targets = deepForestSide ? List.of(Level.OVERWORLD, Level.NETHER) : List.of(DeepForestPortalBlock.DEEP_FOREST);
		List<Candidate> out = new ArrayList<>();
		java.util.Set<String> seen = new java.util.HashSet<>();

		// 1) always listed: this portal's own travel partners (at most one per dimension, marked as current) first,
		// then portals that lead to this one (they count as nearby even if the 64x scale puts them out of range)
		String here = DeepForestPortalBlock.dimId(level);
		List<PortalRegistry.Entry> partners = new ArrayList<>();
		java.util.Set<String> current = new java.util.HashSet<>();
		registry.find(here, bottom).ifPresent(me -> me.pairs.forEach((pd, pp) -> registry.find(pd, pp).ifPresent(p -> {
			partners.add(p);
			current.add(p.dim + "|" + p.pos);
		})));
		partners.addAll(registry.pairedWith(here, bottom));
		for (PortalRegistry.Entry p : partners) {
			if (p.dim.equals(here) || !seen.add(p.dim + "|" + p.pos))
				continue;
			ServerLevel target = server.getLevel(DeepForestPortalBlock.levelKey(p.dim));
			if (target == null || (target.isLoaded(p.pos) && !target.getBlockState(p.pos).is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get())))
				continue;
			double scale = DimensionType.getTeleportationScale(level.dimensionType(), target.dimensionType());
			BlockPos center = new BlockPos((int) Math.floor(bottom.getX() * scale), bottom.getY(), (int) Math.floor(bottom.getZ() * scale));
			String label = current.contains(p.dim + "|" + p.pos) ? p.displayName() + " (current " + dimLabel(p.dim) + " partner)" : p.displayName();
			out.add(new Candidate(p.dim, p.pos, label, (int) Math.round(Math.sqrt(PortalRegistry.horizontalDistSqr(p.pos, center)))));
		}

		// 2) portals in range of where this portal leads
		for (ResourceKey<Level> key : targets) {
			ServerLevel target = server.getLevel(key);
			if (target == null || target == level)
				continue; // never link within the same dimension
			double scale = DimensionType.getTeleportationScale(level.dimensionType(), target.dimensionType());
			BlockPos center = new BlockPos((int) Math.floor(bottom.getX() * scale), bottom.getY(), (int) Math.floor(bottom.getZ() * scale));
			int radius = listRadius(key, wide);
			for (PortalRegistry.Entry e : registry.nearby(DeepForestPortalBlock.dimId(target), center, radius)) {
				// drop portals we can see are gone (only checks already-loaded areas, so this never loads chunks)
				if (target.isLoaded(e.pos) && !target.getBlockState(e.pos).is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get())) {
					registry.remove(e.dim, e.pos);
					continue;
				}
				if (!seen.add(e.dim + "|" + e.pos))
					continue; // already listed as a travel partner
				int dist = (int) Math.round(Math.sqrt(PortalRegistry.horizontalDistSqr(e.pos, center)));
				out.add(new Candidate(e.dim, e.pos, e.displayName(), dist));
				if (out.size() >= MAX_CANDIDATES)
					return out;
			}
		}
		return out;
	}

	public static void sendOpen(ServerPlayer player, ServerLevel level, BlockPos bottom) {
		sendOpen(player, level, bottom, false);
	}

	public static void sendOpen(ServerPlayer player, ServerLevel level, BlockPos bottom, boolean refresh) {
		PortalRegistry registry = PortalRegistry.get(level.getServer());
		PortalRegistry.Entry e = registry.ensure(DeepForestPortalBlock.dimId(level), bottom);
		String linkText = "";
		if (e.hasLink()) {
			String linkDim = e.linkDim.get();
			BlockPos lp = e.linkPos.get();
			String linkName = registry.find(linkDim, lp).map(PortalRegistry.Entry::displayName).orElse("a portal");
			linkText = linkName + " (" + dimLabel(linkDim) + " " + lp.getX() + ", " + lp.getZ() + ")";
		}
		boolean deepForestSide = level.dimension() == DeepForestPortalBlock.DEEP_FOREST;
		boolean canOverride = canOverride(player);
		boolean split = DeepForestPortalBlock.isSplit(level, e);
		StringBuilder partnersText = new StringBuilder();
		e.pairs.forEach((pd, pp) -> {
			if (partnersText.length() > 0)
				partnersText.append(", ");
			partnersText.append(dimLabel(pd)).append(": ").append(registry.find(pd, pp).map(PortalRegistry.Entry::displayName).orElse("portal"));
		});
		PacketDistributor.sendToPlayer(player, new OpenSign(e.dim, bottom, e.name, deepForestSide, e.toNether, split, partnersText.toString(), linkText, canOverride, refresh,
				net.travelboy.thedeepforest.DeepForestConfig.NATURAL_LINK_RANGE.get(), net.travelboy.thedeepforest.DeepForestConfig.ADMIN_LINK_RANGE.get(), candidates(level, bottom, false),
				canOverride ? candidates(level, bottom, true) : List.of()));
	}

	/** The wide admin range is for operators (config adminPermissionLevel, default 2) and, if creativeIsAdmin, creative players; everyone else gets the natural range. */
	public static boolean canOverride(ServerPlayer player) {
		return (player.isCreative() && net.travelboy.thedeepforest.DeepForestConfig.CREATIVE_IS_ADMIN.get()) || player.hasPermissions(net.travelboy.thedeepforest.DeepForestConfig.ADMIN_PERMISSION_LEVEL.get());
	}

	private static void handleAction(SignAction a, IPayloadContext context) {
		if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level))
			return;
		// distance first: the position comes from the client, and looking up a far-away block would load its chunk
		if (player.distanceToSqr(a.portal().getX() + 0.5, a.portal().getY() + 1.0, a.portal().getZ() + 0.5) > MAX_USE_DIST_SQR)
			return;
		if (!level.getBlockState(a.portal()).is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get()))
			return;
		BlockPos bottom = DeepForestPortalBlock.bottomOf(level, a.portal());
		PortalRegistry registry = PortalRegistry.get(level.getServer());
		PortalRegistry.Entry e = registry.ensure(DeepForestPortalBlock.dimId(level), bottom);
		switch (a.action()) {
			case ACTION_RENAME -> {
				String name = a.text().replaceAll("\\p{Cntrl}", "").trim();
				e.name = name.length() > PortalRegistry.MAX_NAME_LENGTH ? name.substring(0, PortalRegistry.MAX_NAME_LENGTH) : name;
			}
			case ACTION_TOGGLE -> {
				if (level.dimension() == DeepForestPortalBlock.DEEP_FOREST)
					e.toNether = !e.toNether;
			}
			case ACTION_LINK -> {
				// only portals this player was offered: other dimension, and within their range (natural, or wide for creative/ops)
				boolean allowed = !a.targetDim().equals(e.dim)
						&& candidates(level, bottom, canOverride(player)).stream().anyMatch(c -> c.dim().equals(a.targetDim()) && c.pos().equals(a.target()));
				if (allowed) {
					// a previous link to another dimension stops being this portal's travel partner there
					if (e.hasLink() && !e.linkDim.get().equals(a.targetDim()) && e.linkPos.get().equals(e.pairs.get(e.linkDim.get())))
						e.pairs.remove(e.linkDim.get());
					e.linkDim = Optional.of(a.targetDim());
					e.linkPos = Optional.of(a.target().immutable());
					// the linked portal becomes this portal's travel partner in that dimension (replacing the old one)
					e.pairs.put(a.targetDim(), a.target().immutable());
				}
			}
			case ACTION_UNLINK -> {
				// forget the linked portal as travel partner too, so the next trip finds the naturally closest portal again
				if (e.hasLink() && e.linkPos.get().equals(e.pairs.get(e.linkDim.get())))
					e.pairs.remove(e.linkDim.get());
				e.clearLink();
			}
			default -> {
			}
		}
		registry.setDirty();
		PortalSignLabels.refreshForPortal(level, bottom); // name / split-side labels may have changed
		PortalSignLabels.refreshDependents(level.getServer(), DeepForestPortalBlock.dimId(level), bottom); // signs that show this portal's name
		// refresh the screen for this player and anyone else nearby who has the same sign open
		// (refresh packets are ignored by clients that don't have this portal's screen open)
		for (ServerPlayer other : level.players())
			if (other == player || other.distanceToSqr(bottom.getX() + 0.5, bottom.getY() + 1.0, bottom.getZ() + 0.5) <= MAX_USE_DIST_SQR * 4)
				sendOpen(other, level, bottom, true);
	}

	@EventBusSubscriber(modid = "the_deep_forest")
	public static class Registration {
		@SubscribeEvent
		public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
			PayloadRegistrar registrar = event.registrar("the_deep_forest");
			// the client half lives in PortalSignScreen, which is only touched on a client
			registrar.playToClient(OpenSign.TYPE, OpenSign.CODEC, (payload, context) -> {
				if (FMLEnvironment.dist.isClient())
					net.travelboy.thedeepforest.custom.client.PortalSignScreen.ClientSetup.handle(payload);
			});
			registrar.playToServer(SignAction.TYPE, SignAction.CODEC, PortalSignNetwork::handleAction);
		}
	}
}
