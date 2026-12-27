package com.yision.creategearsandtavern.content.fluids.drink;

import com.github.ysbbbbbb.kaleidoscopetavern.item.CocktailBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.DrinkBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.MolotovBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.SignatureCocktailBlockItem;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class CGTDrinkCatalog {
   public static final Identifier SIGNATURE_COCKTAIL_ID = Identifier.fromNamespaceAndPath("creategearsandtavern", "signature_cocktail");
   public static final int LEVELLESS_BREW_LEVEL = 0;
   public static final int SERVING_AMOUNT = 250;
   public static final int COCKTAIL_AMOUNT = 250;
   private static final Map<Identifier, CGTDrinkDefinition> BY_ID = new LinkedHashMap<>();
   private static final Map<Item, CGTDrinkDefinition> BY_ITEM = new IdentityHashMap<>();
   private static List<CGTDrinkDefinition> definitions = List.of();
   private static boolean complete;

   private CGTDrinkCatalog() {
   }

   public static CGTDrinkDefinition discover(Identifier itemId, Item item) {
      if (!complete && !BY_ITEM.containsKey(item)) {
         CGTDrinkDefinition.Kind kind;
         if (item instanceof SignatureCocktailBlockItem) {
            kind = CGTDrinkDefinition.Kind.SIGNATURE_COCKTAIL;
         } else if (item instanceof CocktailBlockItem) {
            kind = CGTDrinkDefinition.Kind.COCKTAIL;
         } else if (item instanceof DrinkBlockItem) {
            kind = CGTDrinkDefinition.Kind.DRINK;
         } else {
            if (!(item instanceof MolotovBlockItem)) {
               return null;
            }

            kind = CGTDrinkDefinition.Kind.MOLOTOV;
         }

         Identifier drinkId = itemId;
         if (itemId.equals(Identifier.fromNamespaceAndPath("kaleidoscope_tavern", "signature_cocktail"))) {
            drinkId = SIGNATURE_COCKTAIL_ID;
         }

         CGTDrinkDefinition definition = new CGTDrinkDefinition(itemId, drinkId, item, kind);
         if (BY_ID.putIfAbsent(drinkId, definition) != null) {
            throw new IllegalStateException("Duplicate drink identity: " + drinkId + " for " + itemId);
         } else {
            BY_ITEM.put(item, definition);
            return definition;
         }
      } else {
         return null;
      }
   }

   public static void complete() {
      if (!complete) {
         definitions = BY_ID.values().stream().sorted(Comparator.comparing(definition -> definition.itemId().toString())).toList();

         for (CGTDrinkDefinition definition : definitions) {
            if (definition.containerItem() == null || definition.containerItem() == Items.AIR) {
               throw new IllegalStateException("Missing drink container: " + definition.itemId());
            }
         }

         complete = true;
      }
   }

   public static List<CGTDrinkDefinition> allDefinitions() {
      return complete ? definitions : List.copyOf(BY_ID.values());
   }

   public static CGTDrinkDefinition byItem(Item item) {
      return BY_ITEM.get(item);
   }

   public static CGTDrinkDefinition byDrinkId(Identifier id) {
      CGTDrinkDefinition definition = BY_ID.get(id);
      if (definition == null) {
         throw new IllegalArgumentException("Unknown drink id: " + id);
      } else {
         return definition;
      }
   }

   public static boolean hasDrinkId(Identifier id) {
      return BY_ID.containsKey(id);
   }

   public static int normalizedBrewLevel(Identifier id, int brewLevel) {
      return byDrinkId(id).qualityAware() ? Math.clamp((long)brewLevel, 0, 6) : 0;
   }

   public static boolean isSignatureCocktail(Identifier id) {
      CGTDrinkDefinition definition = BY_ID.get(id);
      return definition != null && definition.componentAware();
   }
}
