package net.travelboy.thedeepforest.gametest;

import net.travelboy.thedeepforest.block.CorruptingObsidianBlock;
import net.travelboy.thedeepforest.custom.EscapeCacheFeature;
import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Dev-only checks (gradlew runGameTestServer): portal lighting through the block tags and the camp grid.
 * With -PwithKubeJS the test script in run/kubejs/server_scripts also logs the portalLit event.
 */
@GameTestHolder("the_deep_forest")
@PrefixGameTestTemplate(false)
public class PortalGameTests {
	/** Builds the 6-block frame around (2,2,2)-(2,3,2) along the x axis and fills it with the given block. */
	private static void frame(GameTestHelper h, Block fill) {
		Block frame = TheDeepForestModBlocks.BURNT_COMPRESSED_XYLEM.get();
		h.setBlock(2, 1, 2, frame);
		h.setBlock(2, 4, 2, frame);
		h.setBlock(1, 2, 2, frame);
		h.setBlock(3, 2, 2, frame);
		h.setBlock(1, 3, 2, frame);
		h.setBlock(3, 3, 2, frame);
		h.setBlock(2, 2, 2, fill);
		h.setBlock(2, 3, 2, fill);
	}

	@GameTest(template = "empty", timeoutTicks = 400)
	public static void obsidianCorruptsIntoPortal(GameTestHelper h) {
		frame(h, Blocks.OBSIDIAN);
		CorruptingObsidianBlock.tryIgnite(h.getLevel(), h.absolutePos(new BlockPos(2, 3, 2)), null);
		h.assertBlockPresent(TheDeepForestModBlocks.CORRUPTING_OBSIDIAN.get(), 2, 2, 2);
		h.succeedWhen(() -> {
			h.assertBlockPresent(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get(), 2, 2, 2);
			h.assertBlockPresent(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get(), 2, 3, 2);
		});
	}

	@GameTest(template = "empty")
	public static void blocksOutsideIgnitersTagDoNothing(GameTestHelper h) {
		frame(h, Blocks.CRYING_OBSIDIAN);
		CorruptingObsidianBlock.tryIgnite(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)), null);
		h.assertBlockPresent(Blocks.CRYING_OBSIDIAN, 2, 2, 2);
		h.succeed();
	}

	@GameTest(template = "empty")
	public static void oneCampChunkPerRegion(GameTestHelper h) {
		int region = net.travelboy.thedeepforest.DeepForestConfig.CAMP_REGION_SIZE.get();
		for (int rx = -2; rx <= 2; rx++)
			for (int rz = -2; rz <= 2; rz++) {
				int count = 0;
				for (int x = 0; x < region; x++)
					for (int z = 0; z < region; z++)
						if (EscapeCacheFeature.isCampChunk(12345L, rx * region + x, rz * region + z))
							count++;
				h.assertTrue(count == 1, "region " + rx + "," + rz + " has " + count + " camp chunks");
			}
		h.succeed();
	}
}
