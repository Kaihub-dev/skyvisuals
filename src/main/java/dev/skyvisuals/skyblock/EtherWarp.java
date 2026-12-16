package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Ether warp target outline: while sneaking with an ether-merged item (or the Etherwarp Conduit), outlines the block
 * the ether transmission would aim at, green when the two blocks above it are free, red otherwise. It only draws
 * a box from a client-side ray cast; the ability itself is the server's, nothing is sent.
 */
public final class EtherWarp {
	/** Base range in blocks; Tuned Transmission adds one per level. */
	static final int BASE_RANGE = 57;

	private EtherWarp() {}

	/** Range for an item's SkyBlock data, or -1 when the item cannot ether warp. Pure (unit-tested). */
	public static int range(CompoundTag data) {
		if (data == null) return -1;
		boolean merged = data.getIntOr("ethermerge", 0) > 0 || "ETHERWARP_CONDUIT".equals(data.getStringOr("id", ""));
		if (!merged) return -1;
		return BASE_RANGE + Math.max(0, data.getIntOr("tuned_transmission", 0));
	}

	static CompoundTag skyblockData(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : data.copyTag();
	}

	public static void emitGizmos(float partialTick) {
		SkyVisualsConfig.SkyBlock cfg = SkyVisualsClient.cfg().skyblock;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!cfg.etherWarp || player == null || mc.level == null || !player.isShiftKeyDown()) return;
		int range = range(skyblockData(player.getMainHandItem()));
		if (range < 0) return;
		HitResult hit = player.pick(range, partialTick, false);
		if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos pos = block.getBlockPos();
		boolean valid = free(mc.level, pos.above()) && free(mc.level, pos.above(2)) && !mc.level.getBlockState(pos).isAir();
		int color = (valid ? cfg.etherWarpColor : cfg.etherWarpInvalidColor) | 0xFF000000;
		int fill = cfg.etherWarpFill ? ARGB.multiplyAlpha(color, 0.25F) : 0;
		dev.skyvisuals.world.WorldDraw.box(new net.minecraft.world.phys.AABB(pos).inflate(0.002), color, 3.0F, fill);
	}

	private static boolean free(Level level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}
}
