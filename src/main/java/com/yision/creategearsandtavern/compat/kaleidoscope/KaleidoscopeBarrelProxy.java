package com.yision.creategearsandtavern.compat.kaleidoscope;

import net.minecraft.core.BlockPos;

public interface KaleidoscopeBarrelProxy {
   BlockPos cgt$getControllerPos();

   void cgt$setControllerPos(BlockPos var1);

   boolean cgt$isProxyPart();

   void cgt$setProxyPart(boolean var1);

   boolean cgt$isStructureInitialized();

   void cgt$setStructureInitialized(boolean var1);

   boolean cgt$isRedstonePowered();

   void cgt$setRedstonePowered(boolean var1);
}
