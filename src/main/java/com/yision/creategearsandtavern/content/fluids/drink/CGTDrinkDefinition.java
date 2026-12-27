package com.yision.creategearsandtavern.content.fluids.drink;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.github.ysbbbbbb.kaleidoscopetavern.item.IHasContainer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

public record CGTDrinkDefinition(Identifier itemId, Identifier drinkId, Item item, CGTDrinkDefinition.Kind kind) {
   public boolean qualityAware() {
      return this.kind == CGTDrinkDefinition.Kind.DRINK;
   }

   public boolean componentAware() {
      return this.kind == CGTDrinkDefinition.Kind.SIGNATURE_COCKTAIL;
   }

   public CGTDrinkDefinition.ServingKind servingKind() {
      return this.kind != CGTDrinkDefinition.Kind.COCKTAIL && !this.componentAware()
         ? CGTDrinkDefinition.ServingKind.BOTTLE
         : CGTDrinkDefinition.ServingKind.COCKTAIL_GLASS;
   }

   public int servingAmount() {
      return 250;
   }

   public Item containerItem() {
      return this.item instanceof IHasContainer container ? container.getContainerItem() : ModItems.EMPTY_BOTTLE;
   }

   public static enum Kind {
      DRINK,
      COCKTAIL,
      SIGNATURE_COCKTAIL,
      MOLOTOV;
   }

   public static enum ServingKind {
      BOTTLE,
      COCKTAIL_GLASS;
   }
}
