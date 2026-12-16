package dev.skyvisuals.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every block change of the client's world, whichever packet or path set it, for the Floor 6 terracotta timers
 * (the same place Odin listens). Read only: the change is untouched.
 * <p>
 * Target class: {@link LevelChunk} (26.2).
 */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
	/** Target: {@code setBlockState(BlockPos, BlockState, int)}, HEAD, so the block still there is the old one. */
	@Inject(method = "setBlockState", at = @At("HEAD"))
	private void skyvisuals$blockChanged(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
		LevelChunk chunk = (LevelChunk) (Object) this;
		if (!chunk.getLevel().isClientSide()) return;
		BlockState old = chunk.getBlockState(pos);
		if (old == state) return;
		dev.skyvisuals.Guard.run("terracotta timers", () -> dev.skyvisuals.world.TerracottaTimers.onBlockChanged(pos, old, state));
	}
}
