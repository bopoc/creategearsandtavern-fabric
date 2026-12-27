package com.yision.creategearsandtavern.registry;

import com.yision.creategearsandtavern.CreateGearsandTavern;
import com.yision.creategearsandtavern.compat.kaleidoscope.cocktail.SignatureCocktailFillingRecipe;
import com.yision.creategearsandtavern.compat.kaleidoscope.shaker.CGTShakerMixingRecipe;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * CGT PORT: в 26.2 RecipeSerializer — record(MapCodec, StreamCodec),
 * регистрируется напрямую в vanilla Registries.RECIPE_SERIALIZER.
 */
public final class CGTRecipeSerializers {
   public static final RecipeSerializer<CGTShakerMixingRecipe> SHAKER_MIXING = register(
      "shaker_mixing", new RecipeSerializer<>(CGTShakerMixingRecipe.MAP_CODEC, CGTShakerMixingRecipe.STREAM_CODEC)
   );
   public static final RecipeSerializer<SignatureCocktailFillingRecipe> SIGNATURE_COCKTAIL_FILLING = register(
      "signature_cocktail_filling", new RecipeSerializer<>(SignatureCocktailFillingRecipe.MAP_CODEC, SignatureCocktailFillingRecipe.STREAM_CODEC)
   );

   private CGTRecipeSerializers() {
   }

   private static <T extends Recipe<?>> RecipeSerializer<T> register(String name, RecipeSerializer<T> serializer) {
      return Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, CreateGearsandTavern.id(name), serializer);
   }

   /** CGT PORT: поля инициализируются при загрузке класса; вызов из onInitialize — для порядка. */
   public static void registerAll() {
   }
}
