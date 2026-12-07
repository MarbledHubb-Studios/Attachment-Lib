package com.marbledhubb.attachments.event;

import com.google.common.collect.Multimap;
import com.marbledhubb.attachments.AttachmentLib;
import com.marbledhubb.attachments.world.item.AttachmentHolderItem;
import com.marbledhubb.attachments.world.item.AttachmentItem;
import com.marbledhubb.attachments.world.item.AttachmentSlotSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import net.neoforged.neoforge.common.util.AttributeUtil;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = AttachmentLib.MOD_ID)
public class ModEvents {
    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        ItemStack from = event.getFrom();
        ItemStack to = event.getTo();

        if (from.getItem() instanceof AttachmentHolderItem) {
            AttachmentHolderItem.getAttachments(from).forEach((slotIndex, attachment) -> {
                if (attachment.getItem() instanceof AttachmentItem attachmentItem)
                    attachmentItem.onUnequip(event.getSlot(), attachment, from, slotIndex, event.getEntity());
            });
        }

        if (to.getItem() instanceof AttachmentHolderItem) {
            AttachmentHolderItem.getAttachments(to).forEach((slotIndex, attachment) -> {
                if (attachment.getItem() instanceof AttachmentItem attachmentItem)
                    attachmentItem.onEquip(event.getSlot(), attachment, to, slotIndex, event.getEntity());
            });
        }
    }

    @SubscribeEvent
    public static void modifyItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof AttachmentHolderItem attachmentHolderItem) {
            event.clearModifiers();
            for (ItemAttributeModifiers.Entry entry : attachmentHolderItem.getAttributeModifiers(event.getDefaultModifiers(), stack).modifiers()) {
                event.addModifier(entry.attribute(), entry.modifier(), entry.slot()); // TODO test that this adds things to the proper slots
            }
        }
    }

    @SubscribeEvent
    public static void modifyItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();

        if (!(stack.getItem() instanceof AttachmentItem item)) return;

        Multimap<Holder<Attribute>, AttributeModifier> modifierMap = AttributeUtil.sortedMap();

        ItemAttributeModifiers modifiers = item.getAttributeModifiers(
                AttachmentSlotSettings.genericSlot(false, false),
                stack,
                ItemStack.EMPTY,
                0
        );

        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            modifierMap.put(entry.attribute(), entry.modifier());
        }

        if (modifierMap.isEmpty()) return;

        List<Component> tooltip = new ArrayList<>();

        tooltip.add(Component.empty());
        tooltip.add(Component.translatable("item.modifiers.attachment").withStyle(ChatFormatting.GOLD));

        AttributeUtil.applyTextFor(
                stack,
                tooltip::add,
                modifierMap,
                AttributeTooltipContext.of(
                        event.getEntity(),
                        event.getContext(),
                        event.getFlags()
                )
        );

        event.getToolTip().addAll(item.getAttributesTooltip(tooltip, stack));
    }
}
