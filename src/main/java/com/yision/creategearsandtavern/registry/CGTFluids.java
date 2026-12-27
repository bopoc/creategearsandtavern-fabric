package com.yision.creategearsandtavern.registry;

import com.github.ysbbbbbb.kaleidoscopetavern.datamap.data.DrinkEffectData;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModDataComponents;
import com.yision.creategearsandtavern.CreateGearsandTavern;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkCatalog;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkDefinition;
import com.yision.creategearsandtavern.content.fluids.drink.KaleidoscopeDrinkVariant;
import com.zurrtum.create.infrastructure.fluids.FluidEntry;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributeHandler;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

public final class CGTFluids {
   /**
    * CGT PORT: имя флюида = имя предмета напитка (ключ описания kaleidoscope —
    * локализуется всеми её языками). Общая точка для JEI/EMI/Jade и любых
    * потребителей transfer API (Create UI покрывает CGTFluidStackNameMixin).
    */
   private static final FluidVariantAttributeHandler DRINK_ATTRIBUTES = new FluidVariantAttributeHandler() {
      @Override
      public Component getName(FluidVariant fluid) {
         CGTDrinkDefinition definition = CGTFluids.definition(fluid.getFluid());
         return definition == null
            ? FluidVariantAttributeHandler.super.getName(fluid)
            : Component.translatable(definition.item().getDescriptionId());
      }
   };
   private static final Map<Identifier, CGTFluids.DrinkFluids> ENTRIES = new LinkedHashMap<>();
   private static final Map<Fluid, CGTDrinkDefinition> BY_FLUID = new IdentityHashMap<>();
   private static boolean ready;
   private static boolean complete;

   private CGTFluids() {
   }

   public static void register() {
      // CGT PORT: в оригинале регистрация откладывалась до BlockEntityTypeAddBlocksEvent.
      // На Fabric Loader вызывает entrypoints НЕ по зависимостям (по порядку модов:
      // creategearsandtavern раньше kaleidoscope_tavern), поэтому на момент нашего
      // onInitialize напитки kaleidoscope ещё не зарегистрированы. Сканируем то, что
      // уже есть, ставим колбэк на позднюю регистрацию предметов, а финализацию
      // (регистрацию флюидов) выполняем в начале (HEAD) BuiltInRegistries.bootStrap() —
      // fabric-registry-sync вызывает его гарантированно после всех entrypoint'ов
      // (MainMixin на выделенном сервере, MinecraftMixin на клиенте), и именно
      // там ванила замораживает реестры — флюиды обязаны быть зарегистрированы до freeze.
      BuiltInRegistries.ITEM.forEach(item -> discover(BuiltInRegistries.ITEM.getKey(item), item));
      RegistryEntryAddedCallback.event(BuiltInRegistries.ITEM).register((rawId, id, item) -> discover(id, item));
      ready = true;
   }

   /**
    * CGT PORT: вызывается из CGTBootstrapMixin в начале BuiltInRegistries.bootStrap()
    * (до выполняющегося там freeze()). Идемпотентно: до нашего onInitialize — no-op,
    * после — финализирует каталог, регистрирует виртуальные флюиды и item-хендлеры.
    */
   public static void finalizeRegistration() {
      if (ready && !complete) {
         complete();
         CGTItems.registerTransfer();
      }
   }

   private static void discover(Identifier itemId, Item item) {
      if (!complete) {
         CGTDrinkDefinition definition = CGTDrinkCatalog.discover(itemId, item);
         if (definition != null) {
            CGTFluids.DrinkFluids fluids = new CGTFluids.DrinkFluids(definition);
            ENTRIES.put(definition.drinkId(), fluids);
            BY_FLUID.put(fluids.source(), definition);
            BY_FLUID.put(fluids.flowing(), definition);
         }
      }
   }

   private static void complete() {
      if (!complete) {
         CGTDrinkCatalog.complete();
         Map<CGTDrinkDefinition, String> paths = new LinkedHashMap<>();
         CGTDrinkCatalog.allDefinitions().forEach(definition -> paths.put(definition, definition.itemId().getPath()));
         Set<CGTDrinkDefinition> qualified = new java.util.HashSet<>();

         boolean changed;
         do {
            changed = false;
            Map<String, CGTDrinkDefinition> owners = new HashMap<>();
            Set<CGTDrinkDefinition> collisions = new java.util.HashSet<>();

            for (Entry<CGTDrinkDefinition, String> entry : paths.entrySet()) {
               for (String path : List.of(entry.getValue(), "flowing_" + entry.getValue())) {
                  CGTDrinkDefinition previous = owners.putIfAbsent(path, entry.getKey());
                  if (previous != null) {
                     collisions.add(previous);
                     collisions.add(entry.getKey());
                  }

                  if (BuiltInRegistries.FLUID.getOptional(id(path)).isPresent()) {
                     collisions.add(entry.getKey());
                  }
               }
            }

            for (CGTDrinkDefinition definition : collisions) {
               if (!definition.itemId().getNamespace().equals("kaleidoscope_tavern") && qualified.add(definition)) {
                  paths.put(definition, definition.itemId().getNamespace() + "/" + definition.itemId().getPath());
                  changed = true;
               }
            }

            if (!collisions.isEmpty() && !changed) {
               throw new IllegalStateException(
                  "Conflicting drink fluid ids after namespace qualification: " + collisions.stream().map(CGTDrinkDefinition::itemId).sorted().toList()
               );
            }
         } while (changed);

         for (Entry<CGTDrinkDefinition, String> entry : paths.entrySet()) {
            CGTFluids.DrinkFluids fluids = ENTRIES.get(entry.getKey().drinkId());
            String path = entry.getValue();
            Registry.register(BuiltInRegistries.FLUID, id(path), fluids.source());
            Registry.register(BuiltInRegistries.FLUID, id("flowing_" + path), fluids.flowing());
            // CGT PORT: JEI/EMI/Jade берут имя флюида через FluidVariantAttributes.getName,
            // а её дефолтный хендлер строит ключ block.<ns>.<path> (в lang его нет →
            // сырой ключ в GUI). Регистрируем атрибут-хендлер с именем предмета напитка.
            FluidVariantAttributes.register(fluids.source(), DRINK_ATTRIBUTES);
            FluidVariantAttributes.register(fluids.flowing(), DRINK_ATTRIBUTES);
            if (qualified.contains(entry.getKey())) {
               CreateGearsandTavern.LOGGER.warn("Drink {} uses {} because its fluid path conflicts", entry.getKey().itemId(), id(path));
            }
         }

         complete = true;
         CreateGearsandTavern.LOGGER.info("Registered {} automatically discovered drinks", ENTRIES.size());
      }
   }

   private static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath("creategearsandtavern", path);
   }

   public static CGTDrinkDefinition definition(Fluid fluid) {
      return BY_FLUID.get(fluid);
   }

   public static CGTFluids.DrinkFluids getEntry(Identifier drinkId) {
      CGTFluids.DrinkFluids fluids = ENTRIES.get(drinkId);
      if (fluids == null) {
         throw new IllegalArgumentException("No fluid entry for drink id: " + drinkId);
      } else {
         return fluids;
      }
   }

   public static int drinkCount() {
      return ENTRIES.size();
   }

   public static FluidStack of(Identifier drinkId, int amount, int brewLevel) {
      FluidStack stack = new FluidStack(getEntry(drinkId).source(), amount);
      stack.set(CGTDataComponents.KALEIDOSCOPE_DRINK_VARIANT, new KaleidoscopeDrinkVariant(drinkId, CGTDrinkCatalog.normalizedBrewLevel(drinkId, brewLevel)));
      return stack;
   }

   public static FluidStack signatureCocktailStack(int amount, List<DrinkEffectData.Entry> effects, int color) {
      FluidStack stack = of(CGTDrinkCatalog.SIGNATURE_COCKTAIL_ID, amount, 0);
      stack.set(ModDataComponents.SIGNATURE_COCKTAIL_EFFECTS, List.copyOf(effects));
      stack.set(ModDataComponents.SIGNATURE_COCKTAIL_COLOR, color);
      return stack;
   }

   public static final class DrinkFluids {
      private final FluidEntry entry;
      private final Fluid source;
      private final Fluid flowing;

      private DrinkFluids(CGTDrinkDefinition definition) {
         // CGT PORT: Create-класс FluidEntry без bucket/block — точный аналог VirtualFluid.
         this.entry = new FluidEntry();
         this.source = this.entry.still;
         this.flowing = this.entry.flowing;
      }

      public Fluid source() {
         return this.source;
      }

      public Fluid flowing() {
         return this.flowing;
      }
   }
}
