package com.paintworld;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class Shop {
	private static final BlockPos ROOM = new BlockPos(0, 280, 0);
	private static final BlockPos EXIT = ROOM.offset(0, 1, -4);
	private static final String[] NAMES = {"Paint Brush", "Water Balloon", "Paint Roller", "Paint Cannon", "Color Gauntlet"};
	private static final int[] PRICES = {0, 50, 500, 2500, 10000};

	private static BlockPos pedestal(int i) {
		return ROOM.offset(i * 2 - 4, 1, 3);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.overworld();
			PaintData data = PaintData.get(level);
			if (server.getTickCount() % 10 == 0) {
				for (long value : data.portals) {
					BlockPos p = BlockPos.of(value);
					if (level.isLoaded(p)) {
						level.sendParticles(ParticleTypes.PORTAL, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 20, 0.3, 0.8, 0.3, 0.1);
					}
				}
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.level() != level || !data.portals.contains(player.blockPosition().asLong())) continue;
				if (player.blockPosition().getY() > 270) {
					Long back = data.returns.get(player.getUUID());
					if (back == null) continue;
					BlockPos p = BlockPos.of(back);
					player.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
				} else {
					buildRoom(player);
					player.teleportTo(ROOM.getX() + 0.5, ROOM.getY() + 1, ROOM.getZ() - 0.5);
				}
			}
		});

		UseBlockCallback.EVENT.register((user, world, hand, hit) -> {
			if (!(user instanceof ServerPlayer player) || hand != InteractionHand.MAIN_HAND || world.dimension() != Level.OVERWORLD) {
				return InteractionResult.PASS;
			}
			for (int i = 0; i < NAMES.length; i++) {
				if (hit.getBlockPos().equals(pedestal(i))) {
					buy(player, i);
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});
	}

	private static void buy(ServerPlayer player, int i) {
		PaintData data = PaintData.get(player.level().getServer().overworld());
		Item[] items = {PaintWorld.brush, PaintWorld.balloon, PaintWorld.roller, PaintWorld.cannon, PaintWorld.gauntlet};
		int owned = data.tiers.getOrDefault(player.getUUID(), 0);
		if (i > owned) {
			int points = data.points.getOrDefault(player.getUUID(), 0);
			if (i > owned + 1) {
				player.displayClientMessage(Component.literal("Buy the " + NAMES[owned + 1] + " first"), true);
				return;
			}
			if (points < PRICES[i]) {
				player.displayClientMessage(Component.literal("Need " + PRICES[i] + " points, you have " + points), true);
				return;
			}
			data.points.put(player.getUUID(), 0);
			data.tiers.put(player.getUUID(), i);
			data.setDirty();
			player.displayClientMessage(Component.literal("You got the " + NAMES[i] + "! Points are now 0"), true);
		}
		PaintWorld.give(player, items[i]);
	}

	private static void set(ServerLevel level, BlockPos pos, Block block, List<BlockPos> colored) {
		level.setBlockAndUpdate(pos, block.defaultBlockState());
		colored.add(pos.immutable());
	}

	// base is the bottom-left block of the opening
	private static void frame(ServerLevel level, BlockPos base, Direction side, List<BlockPos> colored) {
		PaintData data = PaintData.get(level);
		for (int w = -1; w <= 2; w++) {
			for (int h = -1; h <= 3; h++) {
				BlockPos p = base.relative(side, w).above(h);
				boolean edge = w == -1 || w == 2 || h == -1 || h == 3;
				set(level, p, edge ? Blocks.CRYING_OBSIDIAN : Blocks.AIR, colored);
				if (h == 0 && !edge) data.portals.add(p.asLong());
			}
		}
		data.setDirty();
	}

	public static void placePortal(ServerPlayer player, BlockPos base) {
		ServerLevel level = player.level();
		if (level.dimension() != Level.OVERWORLD || base.getY() > 260) return;
		Direction side = player.getDirection().getClockWise();
		for (int w = -1; w <= 2; w++) {
			for (int h = 0; h <= 3; h++) {
				if (!level.getBlockState(base.relative(side, w).above(h)).canBeReplaced()) {
					player.displayClientMessage(Component.literal("Find a flat, open spot for the portal"), true);
					return;
				}
			}
		}
		PaintData.get(level).returns.put(player.getUUID(), player.blockPosition().asLong());
		List<BlockPos> colored = new ArrayList<>();
		// the bottom of the frame replaces the ground
		frame(level, base, side, colored);
		PaintWorld.paintMany(player, colored, false);
	}

	private static void buildRoom(ServerPlayer player) {
		ServerLevel level = player.level();
		if (level.getBlockState(ROOM).is(Blocks.SEA_LANTERN)) return;
		List<BlockPos> colored = new ArrayList<>();
		for (int x = -7; x <= 7; x++) {
			for (int z = -5; z <= 5; z++) {
				boolean wall = Math.abs(x) == 7 || Math.abs(z) == 5;
				set(level, ROOM.offset(x, 0, z), x % 3 == 0 && z % 3 == 0 ? Blocks.SEA_LANTERN : Blocks.WHITE_CONCRETE, colored);
				for (int y = 1; y <= 5; y++) {
					if (wall) set(level, ROOM.offset(x, y, z), Blocks.LIGHT_BLUE_STAINED_GLASS, colored);
				}
			}
		}
		Block[] blocks = {Blocks.EMERALD_BLOCK, Blocks.LAPIS_BLOCK, Blocks.GOLD_BLOCK, Blocks.REDSTONE_BLOCK, Blocks.DIAMOND_BLOCK};
		for (int i = 0; i < blocks.length; i++) {
			set(level, pedestal(i), blocks[i], colored);
			BlockPos p = pedestal(i);
			ArmorStand label = new ArmorStand(level, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
			label.setInvisible(true);
			label.setNoGravity(true);
			label.setCustomName(Component.literal(NAMES[i] + " - " + (PRICES[i] == 0 ? "Free" : PRICES[i] + " points")));
			label.setCustomNameVisible(true);
			level.addFreshEntity(label);
		}
		frame(level, EXIT, Direction.EAST, colored);
		PaintWorld.paintMany(player, colored, false);
	}
}
