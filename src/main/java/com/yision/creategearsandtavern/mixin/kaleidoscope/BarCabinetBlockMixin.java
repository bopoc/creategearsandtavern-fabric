package com.yision.creategearsandtavern.mixin.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarCabinetBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.CellarCabinetBlock;
import com.yision.creategearsandtavern.compat.kaleidoscope.cabinet.BarCabinetLineCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// CGT PORT: updateShape в 26.2 — (state, LevelReader, ScheduledTickAccess, pos, direction,
// neighborPos, neighborState, RandomSource).
@Mixin({BarCabinetBlock.class, CellarCabinetBlock.class})
public class BarCabinetBlockMixin {
   @Inject(
      method = {"updateShape"},
      at = {@At("RETURN")}
   )
   private void cgt$invalidateCabinetLineOnShapeUpdate(
      BlockState state,
      net.minecraft.world.level.LevelReader levelReader,
      net.minecraft.world.level.ScheduledTickAccess scheduledTickAccess,
      BlockPos pos,
      Direction direction,
      BlockPos neighborPos,
      BlockState neighborState,
      net.minecraft.util.RandomSource randomSource,
      CallbackInfoReturnable<BlockState> cir
   ) {
      if (levelReader instanceof Level realLevel && !realLevel.isClientSide()) {
         BarCabinetLineCache.invalidateAround(realLevel, pos);
         BarCabinetLineCache.invalidateAround(realLevel, neighborPos);
      }
   }
}
