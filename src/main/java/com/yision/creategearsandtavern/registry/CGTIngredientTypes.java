package com.yision.creategearsandtavern.registry;

import com.yision.creategearsandtavern.compat.kaleidoscope.cocktail.SignatureCocktailFluidIngredient;
import com.yision.creategearsandtavern.compat.kaleidoscope.shaker.ReadyShakerIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;

/**
 * CGT PORT: NeoForge-реестры IngredientType/FluidIngredientType не существуют
 * в 26.2.
 * - ready_shaker: Fabric CustomIngredientSerializer (vanilla-реестра нет,
 *   Fabric хранит их в собственной карте).
 * - signature_cocktail_fluid: Create Fabric хранит FluidIngredientSerializer
 *   в собственной FluidIngredientSerializer.REGISTRY (строковый ключ);
 *   регистрация происходит при загрузке класса ингредиента.
 */
public final class CGTIngredientTypes {
   private CGTIngredientTypes() {
   }

   public static void register() {
      CustomIngredientSerializer.register(ReadyShakerIngredient.SERIALIZER);
      SignatureCocktailFluidIngredient.touch();
   }
}
