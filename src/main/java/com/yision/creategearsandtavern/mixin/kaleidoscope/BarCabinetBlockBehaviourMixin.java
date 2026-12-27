package com.yision.creategearsandtavern.mixin.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarCabinetBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.CellarCabinetBlock;
import com.yision.creategearsandtavern.compat.kaleidoscope.cabinet.BarCabinetLineCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// CGT PORT: BlockBehaviour.onRemove в 26.2 удалён — вместо него
// affectNeighborsAfterRemoval(BlockState, ServerLevel, BlockPos, boolean).
// Вызывается только на сервере (ServerLevel), поэтому проверка isClientSide не нужна.
// CGT PORT: newState недоступен, проверка "state.getBlock() != newState.getBlock()"
// упразднена — инвалидация кеша при замене шкафа тем же шкафом безвредна (кеш пересобирается).
@Mixin({BlockBehaviour.class})
public class BarCabinetBlockBehaviourMixin {
   @Inject(
      method = {"affectNeighborsAfterRemoval"},
      at = {@At("HEAD")}
   )
   private void cgt$invalidateCabinetLineOnRemove(BlockState state, ServerLevel level, BlockPos pos, boolean moved, CallbackInfo ci) {
      if (state.getBlock() instanceof BarCabinetBlock || state.getBlock() instanceof CellarCabinetBlock) {
         BarCabinetLineCache.invalidateAround(level, pos);
      }
   }
}
