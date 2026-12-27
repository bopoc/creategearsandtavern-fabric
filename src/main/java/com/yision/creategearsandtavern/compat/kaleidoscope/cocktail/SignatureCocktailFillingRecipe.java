package com.yision.creategearsandtavern.compat.kaleidoscope.cocktail;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.zurrtum.create.AllRecipeTypes;
import com.zurrtum.create.foundation.fluid.FluidIngredient;
import com.zurrtum.create.foundation.recipe.CreateRecipe;
import com.yision.creategearsandtavern.registry.CGTRecipeSerializers;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * CGT PORT: в порте Create FillingRecipe — record без точек расширения,
 * поэтому рецепт повторяет его форму (кодек совпадает с FillingRecipe),
 * а захваченный при matches флюид превращается в коктейль в assemble().
 */
public record SignatureCocktailFillingRecipe(ItemStackTemplate result, Ingredient ingredient, FluidIngredient fluidIngredient)
   implements CreateRecipe<com.zurrtum.create.content.fluids.transfer.FillingInput> {
   public static final com.mojang.serialization.MapCodec<SignatureCocktailFillingRecipe> MAP_CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(
      instance -> instance.group(
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(SignatureCocktailFillingRecipe::result),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(SignatureCocktailFillingRecipe::ingredient),
            FluidIngredient.CODEC.fieldOf("fluid_ingredient").forGetter(SignatureCocktailFillingRecipe::fluidIngredient)
         )
         .apply(instance, SignatureCocktailFillingRecipe::new)
   );
   public static final StreamCodec<RegistryFriendlyByteBuf, SignatureCocktailFillingRecipe> STREAM_CODEC = StreamCodec.composite(
      ItemStackTemplate.STREAM_CODEC,
      SignatureCocktailFillingRecipe::result,
      Ingredient.CONTENTS_STREAM_CODEC,
      SignatureCocktailFillingRecipe::ingredient,
      FluidIngredient.PACKET_CODEC,
      SignatureCocktailFillingRecipe::fluidIngredient,
      SignatureCocktailFillingRecipe::new
   );

   @Override
   public boolean matches(com.zurrtum.create.content.fluids.transfer.FillingInput input, net.minecraft.world.level.Level world) {
      // CGT PORT: test() сигнатурного ингредиента фиксирует совпавший флюид (ThreadLocal).
      return this.ingredient.test(input.item()) && this.fluidIngredient.test(input.fluid());
   }

   @Override
   public ItemStack assemble(com.zurrtum.create.content.fluids.transfer.FillingInput input) {
      // CGT PORT: замена rollResults оригинала — из захваченного флюида собирается коктейль.
      FluidStack matchedFluid = SignatureCocktailFluidIngredient.consumeMatchedFluid();
      if (!matchedFluid.isEmpty()) {
         ItemStack cocktail = CocktailFluidConversions.toCocktailItem(matchedFluid);
         if (!cocktail.isEmpty()) {
            return cocktail;
         }
      }

      return this.result.create();
   }

   @Override
   public RecipeSerializer<SignatureCocktailFillingRecipe> getSerializer() {
      return CGTRecipeSerializers.SIGNATURE_COCKTAIL_FILLING;
   }

   @Override
   // CGT PORT: Recipe.getType() в 26.2 возвращает RecipeType<? extends Recipe<T>>;
   // AllRecipeTypes.FILLING — RecipeType<FillingRecipe>, а FillingRecipe тоже
   // CreateRecipe<FillingInput>, поэтому тип совместим напрямую
   public RecipeType<? extends Recipe<com.zurrtum.create.content.fluids.transfer.FillingInput>> getType() {
      return AllRecipeTypes.FILLING;
   }
}
