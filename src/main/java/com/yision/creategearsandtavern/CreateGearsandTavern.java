package com.yision.creategearsandtavern;

import com.mojang.logging.LogUtils;
import com.yision.creategearsandtavern.compat.create.arm.CGTArmInteractionPointTypes;
import com.yision.creategearsandtavern.compat.create.filter.CGTItemAttributeTypes;
import com.yision.creategearsandtavern.compat.kaleidoscope.cabinet.BarCabinetLineCache;
import com.yision.creategearsandtavern.compat.kaleidoscope.CGTKaleidoscopeBarrelFluids;
import com.yision.creategearsandtavern.compat.kaleidoscope.CGTKaleidoscopeSchematicRequirements;
import com.yision.creategearsandtavern.compat.kaleidoscope.cabinet.CGTKaleidoscopeBarCabinets;
import com.yision.creategearsandtavern.compat.kaleidoscope.shaker.CGTKaleidoscopeShakerFluids;
import com.yision.creategearsandtavern.compat.kaleidoscope.shaker.CGTShakerInteractionEvents;
import com.yision.creategearsandtavern.registry.CGTDataComponents;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.yision.creategearsandtavern.registry.CGTIngredientTypes;
import com.yision.creategearsandtavern.registry.CGTRecipeSerializers;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

public class CreateGearsandTavern implements ModInitializer {
   public static final String MOD_ID = "creategearsandtavern";
   public static final Logger LOGGER = LogUtils.getLogger();
   @Nullable
   private static volatile MinecraftServer currentServer;

   @Override
   public void onInitialize() {
      CGTDataComponents.register();
      CGTIngredientTypes.register();
      CGTRecipeSerializers.registerAll();
      CGTShakerInteractionEvents.register();
      // CGT PORT: Fabric Loader вызывает entrypoints в порядке модов, а НЕ по
      // зависимостям — creategearsandtavern (по алфавиту) отрабатывает раньше
      // kaleidoscope_tavern, поэтому напитки ещё не зарегистрированы. Обнаружение
      // напитков здесь только стартует (см. CGTFluids.register), а финализация —
      // регистрация виртуальных флюидов и item-хендлеров — происходит в
      // CGTBootstrapMixin на хвосте BuiltInRegistries.bootStrap().
      CGTFluids.register();
      CGTKaleidoscopeBarrelFluids.registerTransfer();
      CGTKaleidoscopeBarCabinets.registerTransfer();
      CGTKaleidoscopeShakerFluids.registerTransfer();
      CGTArmInteractionPointTypes.register();
      CGTItemAttributeTypes.register();
      CGTKaleidoscopeBarrelFluids.registerCreateCompat();
      CGTKaleidoscopeBarCabinets.registerCreateCompat();
      CGTKaleidoscopeSchematicRequirements.registerCreateCompat();
      ServerLifecycleEvents.SERVER_STARTING.register(server -> currentServer = server);
      // CGT PORT (multiplayer): при выгрузке измерения/мира освобождаем кэш линий
      // шкафов именно этого ServerLevel (иначе ссылки на Level утекают).
      ServerLevelEvents.UNLOAD.register((server, level) -> BarCabinetLineCache.clearLevel(level));
      ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
         if (currentServer == server) {
            currentServer = null;
            // CGT PORT (multiplayer): освобождаем ссылку на Level'ы (утечка) и
            // временные серверные состояния, чтобы не пережили перезаход в мир.
            BarCabinetLineCache.clear();
            CGTKaleidoscopeBarrelFluids.clearServerState();
         }
      });
      LOGGER.info("[Create: Gears and Tavern] Мод загружен (Fabric 26.2): обнаружение напитков отложено до BuiltInRegistries.bootStrap");
   }

   /**
    * CGT PORT: замена ServerLifecycleHooks.getCurrentServer() (NeoForge).
    */
   @Nullable
   public static MinecraftServer currentServer() {
      return currentServer;
   }

   public static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath(MOD_ID, path);
   }
}
