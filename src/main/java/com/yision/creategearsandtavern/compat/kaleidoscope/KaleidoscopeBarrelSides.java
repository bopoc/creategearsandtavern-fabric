package com.yision.creategearsandtavern.compat.kaleidoscope;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public final class KaleidoscopeBarrelSides {
   private KaleidoscopeBarrelSides() {
   }

   public static boolean isAllowedAutomationSide(BlockState state, Direction accessSide) {
      if (accessSide != null && state != null) {
         Direction facing = readFacing(state);
         return facing == null
            ? true
            : accessSide == Direction.UP || accessSide == Direction.DOWN || accessSide == facing || accessSide == facing.getOpposite();
      } else {
         return true;
      }
   }

   private static Direction readFacing(BlockState state) {
      for (Property<?> property : state.getProperties()) {
         if ("facing".equals(property.getName())) {
            return state.getValue(property) instanceof Direction direction ? direction : null;
         }
      }

      return null;
   }
}
