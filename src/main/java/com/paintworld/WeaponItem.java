package com.paintworld;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class WeaponItem extends Item {
	private final int tier;

	public WeaponItem(Properties properties, int tier) {
		super(properties);
		this.tier = tier;
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (!(user instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
		if (tier == 4) {
			PaintWorld.paintEverything(player);
			return InteractionResult.SUCCESS;
		}
		HitResult hit = player.pick(tier == 3 ? 100 : 30, 0, false);
		if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.SUCCESS;
		BlockPos center = ((BlockHitResult) hit).getBlockPos();
		Direction face = ((BlockHitResult) hit).getDirection();
		List<BlockPos> targets = new ArrayList<>();
		if (tier == 1) {
			targets.add(center);
			targets.add(center.relative(player.getDirection()));
		} else {
			int r = tier == 2 ? 2 : 10;
			for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
				boolean inside = tier == 2
						? face.getAxis().choose(p.getX() - center.getX(), p.getY() - center.getY(), p.getZ() - center.getZ()) == 0
						: p.distSqr(center) <= r * r;
				if (inside) targets.add(p.immutable());
			}
		}
		PaintWorld.paintMany(player, targets, true);
		return InteractionResult.SUCCESS;
	}
}
