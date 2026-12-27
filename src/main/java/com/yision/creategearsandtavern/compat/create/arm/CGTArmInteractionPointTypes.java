package com.yision.creategearsandtavern.compat.create.arm;

import com.zurrtum.create.api.registry.CreateRegistries;
import com.zurrtum.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/** CGT PORT: RegisterEvent → Registry.register в Create-реестр ARM_INTERACTION_POINT_TYPE. */
public final class CGTArmInteractionPointTypes {
   private static final ArmInteractionPointType GRAPEVINE_TRELLIS_HARVEST = new GrapevineTrellisHarvestPointType();

   private CGTArmInteractionPointTypes() {
   }

   public static void register() {
      Registry.register(
         CreateRegistries.ARM_INTERACTION_POINT_TYPE,
         Identifier.fromNamespaceAndPath("creategearsandtavern", "grapevine_trellis_harvest"),
         GRAPEVINE_TRELLIS_HARVEST
      );
   }
}
