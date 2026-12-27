package com.yision.creategearsandtavern.compat.create.arm;

import com.github.ysbbbbbb.kaleidoscopetavern.block.plant.GrapevineTrellisBlock;
import com.zurrtum.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.zurrtum.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class GrapevineTrellisHarvestPointType extends ArmInteractionPointType {
   @Override
   public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
      return state.getBlock() instanceof GrapevineTrellisBlock;
   }

   @Override
   public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
      return new GrapevineTrellisHarvestPoint(this, level, pos, state);
   }

   @Override
   public int getPriority() {
      return 100;
   }
}
