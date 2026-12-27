package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.zurrtum.create.AllFluidItemInventory;

/**
 * CGT PORT: в оригинале — RegisterCapabilitiesEvent (FluidHandler.ITEM для
 * предмета шейкера и FluidHandler.BLOCK для ShakerBlockEntity).
 * На Fabric 26.2 item-флюиды Create-машины получают через AllFluidItemInventory.ALL,
 * а блочная форма — через Fabric FluidStorage.SIDED.
 */
public final class CGTKaleidoscopeShakerFluids {
   private CGTKaleidoscopeShakerFluids() {
   }

   public static void registerTransfer() {
      AllFluidItemInventory.ALL.put(ModItems.SHAKER, new AllFluidItemInventory.Entry(ShakerFluidInventory::new));
      net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.SIDED.registerForBlockEntity(
         (be, side) -> new ShakerBlockFluidStorage(be), ModBlocks.SHAKER_BE
      );
   }
}
