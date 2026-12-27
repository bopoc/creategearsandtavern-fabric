package com.yision.creategearsandtavern.compat.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarrelBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.PotionBottleBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.zurrtum.create.api.schematic.nbt.SafeNbtWriterRegistry;
import com.zurrtum.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.zurrtum.create.api.schematic.requirement.SchematicRequirementRegistries.BlockRequirement;
import com.zurrtum.create.content.schematics.requirement.ItemRequirement;
import com.zurrtum.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.zurrtum.create.content.schematics.requirement.ItemRequirement.StrictNbtStackRequirement;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
// CGT PORT: ItemStack.saveOptional(Provider) удалён в 26.2 — сериализация через ItemStack.CODEC
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import org.jetbrains.annotations.Nullable;

/**
 * CGT PORT: API Create Fabric идентичен NeoForge
 * (SimpleRegistry + ItemRequirement), отличается только пакетами и
 * доступом к статическим полям ModBlocks/ModItems без .get().
 */
public final class CGTKaleidoscopeSchematicRequirements {
   private CGTKaleidoscopeSchematicRequirements() {
   }

   public static void registerCreateCompat() {
      SchematicRequirementRegistries.BLOCKS.register(ModBlocks.BARREL, CGTKaleidoscopeSchematicRequirements::barrelRequirement);
      SchematicRequirementRegistries.BLOCKS.register(ModBlocks.GRAPEVINE_TRELLIS, CGTKaleidoscopeSchematicRequirements::grapevineTrellisRequirement);
      SchematicRequirementRegistries.BLOCKS.register(ModBlocks.ICE_GRAPEVINE_TRELLIS, CGTKaleidoscopeSchematicRequirements::grapevineTrellisRequirement);
      SchematicRequirementRegistries.BLOCKS.register(ModBlocks.GOLD_GRAPEVINE_TRELLIS, CGTKaleidoscopeSchematicRequirements::grapevineTrellisRequirement);
      SchematicRequirementRegistries.BLOCKS.register(ModBlocks.POTION_BOTTLE, CGTKaleidoscopeSchematicRequirements::potionBottleRequirement);
      SchematicRequirementRegistries.BLOCKS.register(
         ModBlocks.WATER_BOTTLE,
         (BlockRequirement)(state, blockEntity) -> new ItemRequirement(
            new StrictNbtStackRequirement(PotionContents.createItemStack(Items.POTION, Potions.WATER), ItemUseType.CONSUME)
         )
      );
      SchematicRequirementRegistries.BLOCKS.register(
         ModBlocks.HONEY_BOTTLE, (BlockRequirement)(state, blockEntity) -> new ItemRequirement(ItemUseType.CONSUME, Items.HONEY_BOTTLE)
      );
      SchematicRequirementRegistries.BLOCKS.register(
         ModBlocks.DRAGON_BREATH_BOTTLE, (BlockRequirement)(state, blockEntity) -> new ItemRequirement(ItemUseType.CONSUME, Items.DRAGON_BREATH)
      );
      SchematicRequirementRegistries.BLOCKS.register(
         ModBlocks.XP_BOTTLE, (BlockRequirement)(state, blockEntity) -> new ItemRequirement(ItemUseType.CONSUME, Items.EXPERIENCE_BOTTLE)
      );
      SafeNbtWriterRegistry.REGISTRY.register(ModBlocks.POTION_BOTTLE_BE, CGTKaleidoscopeSchematicRequirements::writePotionBottleData);
      registerLowerHalfRequirement(ModBlocks.STEPLADDER, ModItems.STEPLADDER);
      registerLowerHalfRequirement(ModBlocks.CHALKBOARD, ModItems.CHALKBOARD);
      registerDoubleBlockLowerHalfRequirement(ModBlocks.BELL_PENDANT_LAMP, ModItems.BELL_PENDANT_LAMP);
      registerDoubleBlockLowerHalfRequirement(ModBlocks.YELLOW_PENDANT_LAMP, ModItems.YELLOW_PENDANT_LAMP);
      registerDoubleBlockLowerHalfRequirement(ModBlocks.BLUE_PENDANT_LAMP, ModItems.BLUE_PENDANT_LAMP);
      registerLowerHalfRequirement(ModBlocks.BASE_SANDWICH_BOARD, ModItems.BASE_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.GRASS_SANDWICH_BOARD, ModItems.GRASS_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.ALLIUM_SANDWICH_BOARD, ModItems.ALLIUM_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.AZURE_BLUET_SANDWICH_BOARD, ModItems.AZURE_BLUET_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.CORNFLOWER_SANDWICH_BOARD, ModItems.CORNFLOWER_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.ORCHID_SANDWICH_BOARD, ModItems.ORCHID_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.PEONY_SANDWICH_BOARD, ModItems.PEONY_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.PINK_PETALS_SANDWICH_BOARD, ModItems.PINK_PETALS_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.PITCHER_PLANT_SANDWICH_BOARD, ModItems.PITCHER_PLANT_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.POPPY_SANDWICH_BOARD, ModItems.POPPY_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.SUNFLOWER_SANDWICH_BOARD, ModItems.SUNFLOWER_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.TORCHFLOWER_SANDWICH_BOARD, ModItems.TORCHFLOWER_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.TULIP_SANDWICH_BOARD, ModItems.TULIP_SANDWICH_BOARD);
      registerLowerHalfRequirement(ModBlocks.WITHER_ROSE_SANDWICH_BOARD, ModItems.WITHER_ROSE_SANDWICH_BOARD);
   }

   private static ItemRequirement barrelRequirement(BlockState state, @Nullable BlockEntity blockEntity) {
      return state.getValue(BarrelBlock.LAYER) == AttachFace.FLOOR && state.getValue(BarrelBlock.INDEX) == 4
         ? new ItemRequirement(ItemUseType.CONSUME, ModItems.BARREL)
         : ItemRequirement.INVALID;
   }

   private static ItemRequirement grapevineTrellisRequirement(BlockState state, @Nullable BlockEntity blockEntity) {
      return ItemRequirement.of(ModBlocks.TRELLIS.defaultBlockState(), null)
         .union(new ItemRequirement(ItemUseType.CONSUME, ModItems.GRAPEVINE));
   }

   private static ItemRequirement potionBottleRequirement(BlockState state, @Nullable BlockEntity blockEntity) {
      if (blockEntity instanceof PotionBottleBlockEntity potionBottle) {
         ItemStack potionStack = potionBottle.getPotionStack();
         return potionStack.isEmpty()
            ? ItemRequirement.INVALID
            : new ItemRequirement(new StrictNbtStackRequirement(potionStack.copyWithCount(1), ItemUseType.CONSUME));
      } else {
         return ItemRequirement.INVALID;
      }
   }

   private static void writePotionBottleData(BlockEntity blockEntity, CompoundTag tag, HolderLookup.Provider registries) {
      if (blockEntity instanceof PotionBottleBlockEntity potionBottle) {
         RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, registries);
         tag.put("Item", (CompoundTag)ItemStack.CODEC.encodeStart(ops, potionBottle.getPotionStack()).getOrThrow());
      }
   }

   private static void registerLowerHalfRequirement(Block block, Item item) {
      SchematicRequirementRegistries.BLOCKS.register(block, (BlockRequirement)(state, blockEntity) -> lowerHalfRequirement(state, blockEntity, item));
   }

   private static ItemRequirement lowerHalfRequirement(BlockState state, @Nullable BlockEntity blockEntity, Item item) {
      return state.getValue(BlockStateProperties.HALF) == Half.BOTTOM ? new ItemRequirement(ItemUseType.CONSUME, item) : ItemRequirement.INVALID;
   }

   private static void registerDoubleBlockLowerHalfRequirement(Block block, Item item) {
      SchematicRequirementRegistries.BLOCKS.register(
         block,
         (BlockRequirement)(state, blockEntity) -> state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
            ? new ItemRequirement(ItemUseType.CONSUME, item)
            : ItemRequirement.INVALID
      );
   }
}
