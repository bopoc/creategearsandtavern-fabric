package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.crafting.container.SimpleInput;
import com.github.ysbbbbbb.kaleidoscopetavern.crafting.recipe.ShakerRecipe;
import com.github.ysbbbbbb.kaleidoscopetavern.datamap.data.DrinkEffectData.Entry;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModRecipes;
import com.github.ysbbbbbb.kaleidoscopetavern.item.BottleBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.ShakerItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.SignatureCocktailBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.util.CocktailEffectHelper;
import com.github.ysbbbbbb.kaleidoscopetavern.util.ColorUtils;
import com.github.ysbbbbbb.kaleidoscopetavern.util.CocktailEffectHelper.CollectedData;
import com.github.ysbbbbbb.kaleidoscopetavern.util.neo.ItemStackHandler;
import com.google.common.collect.Lists;
import com.yision.creategearsandtavern.CreateGearsandTavern;
import com.yision.creategearsandtavern.registry.CGTDataComponents;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

public final class ShakerMixing {
   private static final ThreadLocal<ItemStack> CAPTURED_MIXER_RESULT = new ThreadLocal<>();

   private ShakerMixing() {
   }

   public static boolean isReadyShaker(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         if (stack.getItem() != ModItems.SHAKER) {
            return false;
         } else if (ShakerItem.hasResult(stack)) {
            return false;
         } else {
            ItemStackHandler storage = ShakerItem.getStorage(stack);
            int filled = 0;

            for (int i = 0; i < storage.getSlots(); i++) {
               ItemStack ingredient = storage.getStackInSlot(i);
               if (ingredient.isEmpty()) {
                  return false;
               }

               if (!BottleBlockItem.isValidForShaker(ingredient)) {
                  return false;
               }

               filled++;
            }

            return filled == storage.getSlots();
         }
      } else {
         return false;
      }
   }

   public static boolean canCompute(ItemStack stack) {
      if (!isReadyShaker(stack)) {
         return false;
      } else {
         MinecraftServer server = CreateGearsandTavern.currentServer();
         return server != null && mix(stack, server.getRecipeManager(), server.registryAccess()) != null;
      }
   }

   public static boolean captureMixerResult(ItemStack stack) {
      CAPTURED_MIXER_RESULT.remove();
      if (!isReadyShaker(stack)) {
         return false;
      } else {
         MinecraftServer server = CreateGearsandTavern.currentServer();
         if (server == null) {
            return false;
         } else {
            ItemStack result = mix(stack, server.getRecipeManager(), server.registryAccess());
            if (result != null && !result.isEmpty()) {
               CAPTURED_MIXER_RESULT.set(result);
               return true;
            } else {
               return false;
            }
         }
      }
   }

   public static ItemStack consumeCapturedMixerResult() {
      ItemStack result = CAPTURED_MIXER_RESULT.get();
      CAPTURED_MIXER_RESULT.remove();
      return result == null ? ItemStack.EMPTY : result.copy();
   }

   /** CGT PORT: чтение захваченного результата без очистки — для BasinRecipe.matches. */
   public static ItemStack peekCapturedMixerResult() {
      ItemStack result = CAPTURED_MIXER_RESULT.get();
      return result == null ? ItemStack.EMPTY : result.copy();
   }

   @Nullable
   public static ItemStack mix(ItemStack shaker) {
      MinecraftServer server = CreateGearsandTavern.currentServer();
      return server == null ? null : mix(shaker, server.getRecipeManager(), server.registryAccess());
   }

   @Nullable
   public static ItemStack mix(ItemStack shaker, RecipeManager recipeManager, RegistryAccess registryAccess) {
      if (!isReadyShaker(shaker)) {
         return null;
      } else {
         ItemStack shakerCopy = shaker.copy();
         ItemStackHandler storage = ShakerItem.getStorage(shakerCopy);
         List<ItemStack> ingredients = Lists.newArrayList();

         for (int i = 0; i < storage.getSlots(); i++) {
            ItemStack ingredient = storage.getStackInSlot(i);
            if (!ingredient.isEmpty()) {
               ingredients.add(ingredient.copy());
            }
         }

         if (ingredients.size() != storage.getSlots()) {
            return null;
         } else {
            SimpleInput input = new SimpleInput(ingredients);
            ShakerRecipe matchedRecipe = null;

            // CGT PORT: RecipeManager.getAllRecipesFor удалён в 26.2 — обходим getRecipes().
            for (RecipeHolder<?> holder : recipeManager.getRecipes()) {
               if (holder.value() instanceof ShakerRecipe shakerRecipe
                  && shakerRecipe.getType() == ModRecipes.SHAKER_RECIPE
                  && shakerRecipe.matches(input, null)) {
                  matchedRecipe = shakerRecipe;
                  break;
               }
            }

            ItemStack result;
            if (matchedRecipe != null) {
               result = matchedRecipe.assemble(input);
            } else {
               result = new ItemStack(ModItems.SIGNATURE_COCKTAIL);
               CollectedData data = CocktailEffectHelper.collectFromStorage(storage);
               List<Entry> merged = CocktailEffectHelper.mergeEffects(data.effects());
               int color = ColorUtils.mixColors(data.colors());
               SignatureCocktailBlockItem.setEffects(result, merged);
               SignatureCocktailBlockItem.setColor(result, color);
            }

            if (result.isEmpty()) {
               return null;
            } else {
               result.set(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT, 250);
               ShakerItem.setResult(shakerCopy, result);
               return shakerCopy;
            }
         }
      }
   }
}
