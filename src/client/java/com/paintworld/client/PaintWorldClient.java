package com.paintworld.client;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.paintworld.PaintPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;

public class PaintWorldClient implements ClientModInitializer {
	public static final Set<Long> PAINTED = ConcurrentHashMap.newKeySet();
	public static volatile boolean all;

	@Override
	public void onInitializeClient() {
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake()
				.register((model, context) -> new GrayModel(model)));

		ClientPlayNetworking.registerGlobalReceiver(PaintPayload.TYPE, (payload, context) -> {
			if (payload.reset()) {
				PAINTED.clear();
				all = payload.all();
				PAINTED.addAll(payload.positions());
				context.client().levelRenderer.allChanged();
				return;
			}
			for (long value : payload.positions()) {
				PAINTED.add(value);
				BlockPos p = BlockPos.of(value);
				context.client().levelRenderer.setBlocksDirty(
						p.getX(), p.getY(), p.getZ(), p.getX(), p.getY(), p.getZ());
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PAINTED.clear();
			all = false;
		});
	}
}
