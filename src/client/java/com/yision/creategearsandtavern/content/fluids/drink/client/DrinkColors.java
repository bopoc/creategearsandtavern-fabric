package com.yision.creategearsandtavern.content.fluids.drink.client;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModDataComponents;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.yision.creategearsandtavern.CreateGearsandTavern;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkDefinition;
import com.yision.creategearsandtavern.content.fluids.drink.KaleidoscopeDrinkFluid;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.zurrtum.create.client.AllFluidConfigs;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.io.BufferedReader;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRenderHandler;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/**
 * CGT PORT: оригинал выводил цвет напитка скрейпингом пикселей испечённой
 * item-модели (NeoForge IClientFluidTypeExtensions + BakingCompleted + тики).
 * В 26.2 item-модельный пайплайн полностью переделан (submit-рендер,
 * ItemModelResolver, BakedQuad переехал в geometry), поэтому вместо испечённых
 * квадов читаем исходную текстуру layer0 из ресурс-пака (все напитки
 * kaleidoscope — item/generated + layer0) и усредняем пиксели так же, как
 * оригинальный DrinkPalette (альфа-взвешенное среднее + осветление до max>=128).
 * Кэш сбрасывается при перезагрузке ресурсов (аналог BakingCompleted в оригинале).
 * Текстуры — create:block/potion_still|potion_flow (в Fabric-порте Create
 * зельевой флюид рендерится именно ими; в NeoForge были fluid/potion_*).
 */
public final class DrinkColors implements FluidVariantRenderHandler {
   public static final int DEFAULT_COLOR = 12099712;
   public static final int UNKNOWN_COLOR = -4677504;
   private static final DrinkColors INSTANCE = new DrinkColors();
   private static final Material STILL = new Material(Identifier.fromNamespaceAndPath("create", "block/potion_still"));
   private static final Material FLOWING = new Material(Identifier.fromNamespaceAndPath("create", "block/potion_flow"));
   private static final int MAX_PARENT_DEPTH = 8;
   // CGT PORT (multiplayer): цвет флюида запрашивается и с рабочих потоков мешинга
   // чанков (Sodium/vanilla), и с потока перезагрузки ресурсов — нужна потокобезопасная карта.
   private static final Map<Identifier, Integer> BASE_COLORS = new java.util.concurrent.ConcurrentHashMap<>();

   private DrinkColors() {
   }

   public static void registerClient() {
      // CGT PORT: финализация каталога напитков происходит позже entrypoint'ов
      // (см. CGTFluids.finalizeRegistration — HEAD BuiltInRegistries.bootStrap),
      // поэтому подписываемся на появление флюидов в реестре и регистрируем
      // рендер по мере регистрации наших виртуальных напитков.
      RegistryEntryAddedCallback.event(BuiltInRegistries.FLUID).register((rawId, id, fluid) -> {
         CGTDrinkDefinition definition = CGTFluids.definition(fluid);
         if (definition == null) {
            return;
         }

         // CGT PORT: Fluid.getFlowing() в 26.2 есть только у FlowingFluid, а ключ
         // AllFluidConfigs.MODEL — FlowingFluid; FluidEntry.still — FlowableFluid.
         CGTFluids.DrinkFluids entry = CGTFluids.getEntry(definition.drinkId());
         // CGT PORT: вместо IClientFluidTypeExtensions — Fabric FluidVariantRenderHandler;
         // Create Fabric берёт тинт мира через FluidVariantRendering.getColor (fallback в AllFluidConfigs.getTint).
         FluidVariantRendering.register(fluid, INSTANCE);
         if (entry.source() == fluid) {
            // CGT PORT: замена IClientFluidTypeExtensions.getStillTexture/getFlowingTexture —
            // виртуальные флюиды рендерятся в танках через AllFluidConfigs.MODEL (подмешивается
            // миксином Create в FluidStateModelSet); Create сам регистрирует модель и для flowing.
            // Ключ модели — FlowingFluid (виртуальный флюид — FlowingFluid).
            AllFluidConfigs.MODEL.put((FlowingFluid)fluid, new FluidModel.Unbaked(STILL, FLOWING, null, null));
         }
      });
      // CGT PORT: вместо BakingCompleted из оригинала — сброс кэша цветов при
      // перезагрузке ресурсов (текстуры могут поменяться).
      ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
         @Override
         public Identifier getFabricId() {
            return Identifier.fromNamespaceAndPath(CreateGearsandTavern.MOD_ID, "drink_colors");
         }

         @Override
         public void onResourceManagerReload(ResourceManager resourceManager) {
            BASE_COLORS.clear();
         }
      });
   }

   public static Component name(CGTDrinkDefinition definition) {
      return Component.translatable(definition.item().getDescriptionId());
   }

   public static int color(FluidVariant variant) {
      CGTDrinkDefinition definition = CGTFluids.definition(variant.getFluid());
      if (definition == null) {
         return UNKNOWN_COLOR;
      } else {
         FluidStack sample = new FluidStack(variant.getFluid(), 1, (DataComponentPatch)variant.getComponentsPatch());
         int base = baseColor(definition);
         if (definition.componentAware()) {
            Integer cocktailColor = sample.getComponents().get(ModDataComponents.SIGNATURE_COCKTAIL_COLOR);
            if (cocktailColor != null && cocktailColor > 0) {
               base = cocktailColor;
            }
         }

         int level = KaleidoscopeDrinkFluid.variant(sample).brewLevel();
         float brightness = definition.qualityAware() && level > 0 ? 0.78F + Math.min(level, 7) * 0.05F : 1.0F;
         int red = Math.min(255, Math.round((base >> 16 & 0xFF) * brightness));
         int green = Math.min(255, Math.round((base >> 8 & 0xFF) * brightness));
         int blue = Math.min(255, Math.round((base & 0xFF) * brightness));
         return 0xFF000000 | red << 16 | green << 8 | blue;
      }
   }

   /**
    * CGT PORT: базовый цвет напитка — скрейп текстуры layer0 item-модели
    * (аналог representative() из DrinkPalette оригинала).
    */
   private static int baseColor(CGTDrinkDefinition definition) {
      return BASE_COLORS.computeIfAbsent(definition.itemId(), DrinkColors::scrape);
   }

   private static int scrape(Identifier itemId) {
      try {
         ResourceManager resources = Minecraft.getInstance().getResourceManager();
         Identifier texture = resolveTexture(
            resources, Identifier.fromNamespaceAndPath(itemId.getNamespace(), "models/item/" + itemId.getPath() + ".json"), 0
         );
         if (texture == null) {
            return DEFAULT_COLOR;
         }

         Identifier textureLocation = Identifier.fromNamespaceAndPath(
            texture.getNamespace(), "textures/" + texture.getPath() + ".png"
         );
         Optional<Resource> resource = resources.getResource(textureLocation);
         if (resource.isEmpty()) {
            return DEFAULT_COLOR;
         }

         try (NativeImage image = NativeImage.read((InputStream)resource.get().open())) {
            int width = image.getWidth();
            int frameHeight = Math.min(image.getHeight(), width);
            double red = 0.0;
            double green = 0.0;
            double blue = 0.0;
            double weight = 0.0;

            for (int y = 0; y < frameHeight; y++) {
               for (int x = 0; x < width; x++) {
                  int pixel = image.getPixel(x, y);
                  int alpha = pixel >>> 24;
                  if (alpha != 0) {
                     double amount = alpha / (255.0 * width * frameHeight);
                     red += (pixel >> 16 & 0xFF) * amount;
                     green += (pixel >> 8 & 0xFF) * amount;
                     blue += (pixel & 0xFF) * amount;
                     weight += amount;
                  }
               }
            }

            if (weight == 0.0) {
               return DEFAULT_COLOR;
            }

            red /= weight;
            green /= weight;
            blue /= weight;
            double maximum = Math.max(red, Math.max(green, blue));
            if (maximum == 0.0) {
               return 8421504;
            }

            double brightness = Math.max(1.0, 128.0 / maximum);
            return (int)Math.round(red * brightness) << 16 | (int)Math.round(green * brightness) << 8 | (int)Math.round(blue * brightness);
         }
      } catch (Exception var16) {
         CreateGearsandTavern.LOGGER.debug("Cannot scrape drink color for {}", itemId, var16);
         return DEFAULT_COLOR;
      }
   }

   /**
    * CGT PORT: resolving текстуры модели из JSON — сначала textures.layer0,
    * иначе первое попавшееся значение textures, иначе подъём по parent-цепочке.
    */
   @Nullable
   private static Identifier resolveTexture(ResourceManager resources, Identifier modelId, int depth) {
      if (depth > MAX_PARENT_DEPTH) {
         return null;
      }

      Optional<Resource> resource = resources.getResource(modelId);
      if (resource.isEmpty()) {
         return null;
      }

      JsonObject json;
      try (BufferedReader reader = resource.get().openAsReader()) {
         json = JsonParser.parseReader(reader).getAsJsonObject();
      } catch (Exception var11) {
         CreateGearsandTavern.LOGGER.debug("Cannot parse drink model {}", modelId, var11);
         return null;
      }

      JsonObject textures = json.getAsJsonObject("textures");
      if (textures != null) {
         JsonElement layer0 = textures.get("layer0");
         if (layer0 == null && !textures.entrySet().isEmpty()) {
            layer0 = textures.entrySet().iterator().next().getValue();
         }

         if (layer0 != null && layer0.isJsonPrimitive()) {
            try {
               return Identifier.parse(layer0.getAsString());
            } catch (Exception var10) {
               return null;
            }
         }
      }

      JsonElement parent = json.get("parent");
      if (parent != null && parent.isJsonPrimitive()) {
         try {
            Identifier parentId = Identifier.parse(parent.getAsString());
            return resolveTexture(resources, Identifier.fromNamespaceAndPath(parentId.getNamespace(), "models/" + parentId.getPath() + ".json"), depth + 1);
         } catch (Exception var9) {
            return null;
         }
      }

      return null;
   }

   @Override
   public int getColor(FluidVariant fluidVariant, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
      return color(fluidVariant);
   }
}
