package com.yision.creategearsandtavern.compat.create.filter;

import com.zurrtum.create.api.registry.CreateRegistries;
import com.zurrtum.create.content.logistics.item.filter.attribute.ItemAttributeType;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/** CGT PORT: RegisterEvent → Registry.register в Create-реестр ITEM_ATTRIBUTE_TYPE. */
public final class CGTItemAttributeTypes {
   public static final ItemAttributeType TAVERN_QUALITY = new TavernQualityAttribute.Type();

   private CGTItemAttributeTypes() {
   }

   public static void register() {
      Registry.register(
         CreateRegistries.ITEM_ATTRIBUTE_TYPE,
         Identifier.fromNamespaceAndPath("creategearsandtavern", "tavern_quality"),
         TAVERN_QUALITY
      );
   }
}
