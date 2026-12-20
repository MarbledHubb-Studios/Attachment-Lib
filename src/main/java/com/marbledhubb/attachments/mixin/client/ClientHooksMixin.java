package com.marbledhubb.attachments.mixin.client;

import com.marbledhubb.attachments.world.item.AttachmentHolderItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@OnlyIn(Dist.CLIENT)
@Mixin(ClientHooks.class)
public class ClientHooksMixin {
    @Inject(method = "getArmorModel", at = @At("RETURN"), cancellable = true, remap = false)
    private static void modifyArmorModel(LivingEntity livingEntity, ItemStack itemStack, EquipmentSlot slot, HumanoidModel<?> _default, CallbackInfoReturnable<Model> cir) {
        if (itemStack.getItem() instanceof AttachmentHolderItem) {
            Model result = AttachmentHolderItem.getArmorModel(cir.getReturnValue(), livingEntity, itemStack, slot);
            cir.setReturnValue(result);
        }
    }
}
