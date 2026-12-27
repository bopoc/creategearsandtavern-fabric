package com.yision.creategearsandtavern.registry;

import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkCatalog;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkDefinition;
import com.yision.creategearsandtavern.content.fluids.drink.DrinkItemFluidInventory;
import com.zurrtum.create.AllFluidItemInventory;
import net.minecraft.world.item.Item;

public final class CGTItems {
   private CGTItems() {
   }

   /**
    * CGT PORT: в оригинале — event.registerItem(Capabilities.FluidHandler.ITEM, ...).
    * На Fabric 26.2 Create-машины получают item-флюиды через
    * AllFluidItemInventory (FluidHelper.getFluidInventory), поэтому регистрируемся там.
    */
   public static void registerTransfer() {
      for (CGTDrinkDefinition definition : CGTDrinkCatalog.allDefinitions()) {
         registerInventory(definition.item());
         registerInventory(definition.containerItem());
      }
   }

   private static void registerInventory(Item item) {
      AllFluidItemInventory.ALL.put(item, new AllFluidItemInventory.Entry(DrinkItemFluidInventory::new));
   }
}
