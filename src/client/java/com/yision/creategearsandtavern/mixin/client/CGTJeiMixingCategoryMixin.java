package com.yision.creategearsandtavern.mixin.client;

import com.zurrtum.create.AllRecipeTypes;
import com.zurrtum.create.client.compat.jei.category.MixingCategory;
import com.zurrtum.create.content.kinetics.mixer.MixingRecipe;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CGT PORT: наш шейкерный рецепт (CGTShakerMixingRecipe) зарегистрирован под типом
 * create:mixing — иначе миксер Create его не найдёт (matchStaticFilters сравнивает
 * type == AllRecipeTypes.MIXING). Но create-fly в JEI-плагине кастует ВСЕ рецепты
 * типа create:mixing к MixingRecipe (record, наследоваться нельзя) — JEI падал с
 * ClassCastException при регистрации. Фильтруем чужие классы в выдаче категории.
 * Аналогичный каст есть и в RRV-совместимости create-fly (client.compat.rrv) —
 * миксин туда не добавлен (RRV в тестовой сборке отсутствует; см. PORTING_NOTES).
 */
@Mixin({MixingCategory.class})
public abstract class CGTJeiMixingCategoryMixin {
   @Inject(
      method = {"getRecipes"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void cgt$skipForeignMixingRecipes(
      RecipeMap preparedRecipes, CallbackInfoReturnable<List<RecipeHolder<MixingRecipe>>> cir
   ) {
      cir.setReturnValue(
         preparedRecipes
            .byType(AllRecipeTypes.MIXING)
            .stream()
            .filter(entry -> entry.value() instanceof MixingRecipe)
            .toList()
      );
   }
}
