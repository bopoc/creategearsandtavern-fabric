package com.yision.creategearsandtavern.registry;

import com.mojang.serialization.Codec;
import com.yision.creategearsandtavern.CreateGearsandTavern;
import com.yision.creategearsandtavern.content.fluids.drink.KaleidoscopeDrinkVariant;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;

public final class CGTDataComponents {
   public static final DataComponentType<KaleidoscopeDrinkVariant> KALEIDOSCOPE_DRINK_VARIANT = DataComponentType.<KaleidoscopeDrinkVariant>builder()
      .persistent(KaleidoscopeDrinkVariant.CODEC)
      .networkSynchronized(KaleidoscopeDrinkVariant.STREAM_CODEC)
      .build();
   public static final DataComponentType<Integer> SHAKER_COCKTAIL_AMOUNT = DataComponentType.<Integer>builder()
      .persistent(Codec.INT)
      .networkSynchronized(ByteBufCodecs.VAR_INT)
      .build();
   public static final DataComponentType<DataComponentPatch> DRINK_ITEM_COMPONENTS = DataComponentType.<DataComponentPatch>builder()
      .persistent(DataComponentPatch.CODEC)
      .networkSynchronized(DataComponentPatch.STREAM_CODEC)
      .build();

   private CGTDataComponents() {
   }

   public static void register() {
      register("kaleidoscope_drink_variant", KALEIDOSCOPE_DRINK_VARIANT);
      register("shaker_cocktail_amount", SHAKER_COCKTAIL_AMOUNT);
      register("drink_item_components", DRINK_ITEM_COMPONENTS);
   }

   private static <T> void register(String name, DataComponentType<T> type) {
      Registry.register(
         BuiltInRegistries.DATA_COMPONENT_TYPE,
         Identifier.fromNamespaceAndPath(CreateGearsandTavern.MOD_ID, name),
         type
      );
   }
}
