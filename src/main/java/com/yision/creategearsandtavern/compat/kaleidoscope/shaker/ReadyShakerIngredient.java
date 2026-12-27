package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.mojang.serialization.MapCodec;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * CGT PORT: NeoForge ICustomIngredient → Fabric CustomIngredient.
 */
public final class ReadyShakerIngredient implements CustomIngredient {
   public static final Identifier ID = Identifier.fromNamespaceAndPath("creategearsandtavern", "ready_shaker");
   private static final ReadyShakerIngredient INSTANCE = new ReadyShakerIngredient();
   // CGT PORT: MapCodec.unit/StreamCodec.unit принимают константное значение, не лямбду
   public static final MapCodec<ReadyShakerIngredient> CODEC = MapCodec.unit(INSTANCE);
   public static final StreamCodec<RegistryFriendlyByteBuf, ReadyShakerIngredient> STREAM_CODEC = StreamCodec.unit(INSTANCE);
   public static final CustomIngredientSerializer<ReadyShakerIngredient> SERIALIZER = new CustomIngredientSerializer<>() {
      @Override
      public Identifier getIdentifier() {
         return ReadyShakerIngredient.ID;
      }

      @Override
      public MapCodec<ReadyShakerIngredient> getCodec() {
         return ReadyShakerIngredient.CODEC;
      }

      @Override
      public StreamCodec<RegistryFriendlyByteBuf, ReadyShakerIngredient> getStreamCodec() {
         return ReadyShakerIngredient.STREAM_CODEC;
      }
   };

   public static ReadyShakerIngredient instance() {
      return INSTANCE;
   }

   private ReadyShakerIngredient() {
   }

   @Override
   public boolean test(ItemStack stack) {
      return ShakerMixing.captureMixerResult(stack);
   }

   @Override
   public Stream<Holder<Item>> items() {
      return Stream.empty();
   }

   @Override
   public boolean requiresTesting() {
      return true;
   }

   @Override
   public CustomIngredientSerializer<?> getSerializer() {
      return SERIALIZER;
   }
}
