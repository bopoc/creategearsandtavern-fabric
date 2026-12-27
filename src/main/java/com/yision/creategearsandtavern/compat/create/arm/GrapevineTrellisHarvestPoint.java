package com.yision.creategearsandtavern.compat.create.arm;

import com.github.ysbbbbbb.kaleidoscopetavern.block.plant.GrapeCropBlock;
import com.zurrtum.create.catnip.nbt.NBTHelper;
import com.zurrtum.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.zurrtum.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.zurrtum.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import com.zurrtum.create.foundation.utility.BlockHelper;
// CGT PORT: create-fly 6.0.9-3 ������ API ��� ���������� (anyMatch/extract(CountFunc)/countSpace/insert(limit))
import com.zurrtum.create.infrastructure.items.ContainerExtension.CountFunc;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
// CGT PORT: GameRules ��॥堫 � net.minecraft.world.level.gamerules (26.2)
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** CGT PORT: API ArmInteractionPoint Fabric-���� ᮢ������ � NeoForge. */
public class GrapevineTrellisHarvestPoint extends ArmInteractionPoint {
   private final List<ItemStack> pendingDrops = new ArrayList<>();

   public GrapevineTrellisHarvestPoint(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state) {
      super(type, level, pos, state);
      this.mode = Mode.TAKE;
   }

   @Override
   public void cycleMode() {
      this.mode = Mode.TAKE;
   }

   @Override
   public int countSpace(ArmBlockEntity armBlockEntity, ItemStack stack, int limit) {
      return 0;
   }

   @Override
   public int insert(ArmBlockEntity armBlockEntity, ItemStack stack, int limit) {
      return 0;
   }

   @Override
   public boolean anyMatch(ArmBlockEntity armBlockEntity, Predicate<ItemStack> predicate) {
      if (!this.pendingDrops.isEmpty()) {
         for (ItemStack stack : this.pendingDrops) {
            if (!stack.isEmpty() && predicate.test(stack)) {
               return true;
            }
         }

         return false;
      }

      for (ItemStack stack : this.getCropDrops()) {
         if (!stack.isEmpty() && predicate.test(stack)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public ItemStack extract(ArmBlockEntity armBlockEntity, CountFunc func) {
      if (!this.pendingDrops.isEmpty()) {
         return this.takeFromPending(func);
      }

      boolean acceptable = false;

      for (ItemStack stack : this.getCropDrops()) {
         if (!stack.isEmpty() && func.compute(stack, stack.getCount()) < stack.getCount()) {
            acceptable = true;
            break;
         }
      }

      if (!acceptable) {
         return ItemStack.EMPTY;
      }

      this.performHarvest(this.pos.below());
      return this.takeFromPending(func);
   }

   @Override
   protected Vec3 getInteractionPositionVector() {
      return Vec3.atLowerCornerOf(this.pos.below()).add(0.5, 0.75, 0.5);
   }

   @Override
   protected void serialize(CompoundTag nbt, BlockPos anchor) {
      super.serialize(nbt, anchor);
      // CGT PORT: NBTHelper.writeItemList 㤠�� � 26.2 - item-ᯨ᮪ �१ ItemStack.CODEC
      RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, this.level.registryAccess());
      nbt.put("PendingDrops", NBTHelper.writeCompoundList(this.pendingDrops, stack -> (CompoundTag)ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()));
   }

   @Override
   protected void deserialize(CompoundTag nbt, BlockPos anchor) {
      super.deserialize(nbt, anchor);
      this.pendingDrops.clear();
      // CGT PORT: CompoundTag.contains/getList � 26.2 ��� ⨯�-��㬥��
      nbt.getList("PendingDrops").ifPresent(list -> {
         RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, this.level.registryAccess());
         this.pendingDrops.addAll(NBTHelper.readCompoundList(list, tag -> ItemStack.CODEC.parse(ops, tag).getOrThrow()));
      });
      this.pendingDrops.removeIf(ItemStack::isEmpty);
      this.mode = Mode.TAKE;
   }

   private boolean hasMatureCropBelow() {
      BlockState cropState = this.level.getBlockState(this.pos.below());
      return cropState.getBlock() instanceof GrapeCropBlock cropBlock && cropBlock.isMaxAge(cropState);
   }

   private ServerLevel getServerLevelIfDropsAllowed() {
      if (this.level instanceof ServerLevel serverLevel) {
         // CGT PORT: GameRules.RULE_DOBLOCKDROPS -> BLOCK_DROPS, get() �����頥� Boolean
         if (!serverLevel.getGameRules().get(GameRules.BLOCK_DROPS)) {
            return null;
         } else {
            // CGT PORT: ���� restoringBlockSnapshots 㤠���� � 26.2 - ��堭���
            // block-snapshot restore �࠭ �� Level, �஢�જ� ����� �� �㦭�
            return serverLevel;
         }
      } else {
         return null;
      }
   }

   private List<ItemStack> getCropDrops() {
      if (!this.hasMatureCropBelow()) {
         return List.of();
      }

      ServerLevel serverLevel = this.getServerLevelIfDropsAllowed();
      if (serverLevel == null) {
         return List.of();
      }

      BlockPos cropPos = this.pos.below();
      BlockState cropState = this.level.getBlockState(cropPos);
      return Block.getDrops(cropState, serverLevel, cropPos, null);
   }

   private void performHarvest(BlockPos cropPos) {
      BlockHelper.destroyBlock(this.level, cropPos, 1.0F, stack -> {
         if (!stack.isEmpty()) {
            this.pendingDrops.add(stack.copy());
         }
      });
   }

   private ItemStack takeFromPending(CountFunc func) {
      for (int i = 0; i < this.pendingDrops.size(); i++) {
         ItemStack stack = this.pendingDrops.get(i);
         if (!stack.isEmpty()) {
            int count = stack.getCount();
            int remaining = func.compute(stack, count);
            if (remaining < count) {
               int extracted = count - remaining;
               ItemStack result = stack.copyWithCount(extracted);
               stack.shrink(extracted);
               if (stack.isEmpty()) {
                  this.pendingDrops.remove(i);
               }

               return result;
            }
         }
      }

      return ItemStack.EMPTY;
   }
}
