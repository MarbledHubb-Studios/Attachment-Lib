package com.marbledhubb.attachments.world.item;

import com.marbledhubb.attachments.AttachmentLib;
import com.marbledhubb.attachments.client.AttachmentRenderer;
import com.marbledhubb.attachments.client.AttachmentRendererRegistry;
import com.marbledhubb.attachments.client.model.AttachmentHolderArmorModel;
import com.marbledhubb.attachments.component.ModDataComponents;
import com.marbledhubb.attachments.util.EquipmentUtil;
import net.minecraft.client.model.Model;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

public interface AttachmentHolderItem {
    AttachmentSlotSettings[] getAttachmentSlotSettings();

    //TODO ammunition like arrows for bows (and actual ammo e.g tacz guns) consumed from generic storage slots. refer to https://discord.com/channels/1459427496784298150/1491653851093401858/1519550589246111805 from ar task post - mn

    // TODO allow quick attachment swapping -aimi
    default boolean tryAttachItem(ItemStack holderStack, ItemStack possibleAttachmentStack, LivingEntity entity, boolean fromUse) {
        boolean isAttachmentItem = possibleAttachmentStack.getItem() instanceof AttachmentItem;

        TreeMap<Integer, ItemStack> attachments = getAttachments(holderStack);

        int slotIndex = 0;
        for (AttachmentSlotSettings slotSettings : getAttachmentSlotSettings()) {
            if (!attachments.containsKey(slotIndex)) {
                if (slotSettings.canPlace(possibleAttachmentStack) &&
                        (!isAttachmentItem ||
                                (fromUse ?
                                        ((AttachmentItem) possibleAttachmentStack.getItem()).canAttachFromUse(slotSettings, possibleAttachmentStack, holderStack, slotIndex, entity) :
                                        ((AttachmentItem) possibleAttachmentStack.getItem()).canAttach(slotSettings, possibleAttachmentStack, holderStack, slotIndex, entity)
                                )
                        )
                ) {
                    attachItem(holderStack, possibleAttachmentStack, slotSettings, slotIndex, entity, fromUse);
                    possibleAttachmentStack.setCount(0);
                    return true;
                }
            }
            slotIndex++;
        }
        return false;
    }

    private static void attachItem(ItemStack holderStack, ItemStack attachmentStack, AttachmentSlotSettings slotSettings, int slotIndex, LivingEntity entity, boolean fromUse) {
        if (attachmentStack.getItem() instanceof AttachmentItem attachmentItem) {
            if (fromUse) {
                attachmentItem.onAttachFromUse(slotSettings, attachmentStack, holderStack, slotIndex, entity);
            } else {
                attachmentItem.onAttach(slotSettings, attachmentStack, holderStack, slotIndex, entity);
            }

            EquipmentSlot equipmentSlot = EquipmentUtil.findEquipmentSlot(entity, holderStack);
            if (equipmentSlot != null) attachmentItem.onEquip(equipmentSlot, attachmentStack, holderStack, slotIndex, entity);
        }
        playAttachSound(holderStack, attachmentStack, entity);

        TreeMap<Integer, ItemStack> attachments = getAttachments(holderStack);
        attachments.put(slotIndex, attachmentStack);
        holderStack.set(ModDataComponents.ATTACHMENTS, attachments);
    }

    private static void playAttachSound(ItemStack holderStack, ItemStack attachmentStack, Entity entity) {
        if (attachmentStack.getItem() instanceof AttachmentItem item) {
            entity.playSound(item.getAttachSound().value(), 1.0F, 1.0F);
        } else if (holderStack.getItem() instanceof Equipable item) {
            entity.playSound(item.getEquipSound().value(), 1.0F, 1.0F);
        }
    }

    default Optional<ItemStack> tryDetachItem(boolean detachFirst, ItemStack holderStack, LivingEntity entity) {
        TreeMap<Integer, ItemStack> attachments = getAttachments(holderStack);
        if (attachments.isEmpty()) return Optional.empty();

        int slotIndex = detachFirst ? attachments.firstKey() : getSelectedSlotIndex(holderStack);

        AttachmentSlotSettings[] slotSettingsArray = getAttachmentSlotSettings();
        if (slotIndex < 0 || slotIndex >= slotSettingsArray.length) return Optional.empty();

        AttachmentSlotSettings slotSettings = slotSettingsArray[slotIndex];
        ItemStack attachmentStack = attachments.get(slotIndex);

        if (attachmentStack == null || (attachmentStack.getItem() instanceof AttachmentItem item &&
                !item.canDetach(slotSettings, attachmentStack, holderStack, slotIndex, entity))) return Optional.empty();

        return detachItem(holderStack, slotSettings, slotIndex, attachmentStack, entity);
    }

    private static Optional<ItemStack> detachItem(ItemStack holderStack, AttachmentSlotSettings slotSettings, int slotIndex, ItemStack attachmentStack, LivingEntity entity) {
        if (attachmentStack.getItem() instanceof AttachmentItem attachmentItem) {
            attachmentItem.onDetach(slotSettings, attachmentStack, holderStack, slotIndex, entity);

            EquipmentSlot equipmentSlot = EquipmentUtil.findEquipmentSlot(entity, holderStack);
            if (equipmentSlot != null) attachmentItem.onUnequip(equipmentSlot, attachmentStack, holderStack, slotIndex, entity);
        }

        TreeMap<Integer, ItemStack> attachments = getAttachments(holderStack);
        attachments.remove(slotIndex);

        if (attachments.isEmpty()) {
            holderStack.remove(ModDataComponents.ATTACHMENTS);
        } else {
            holderStack.set(ModDataComponents.ATTACHMENTS, attachments);
        }

        if (getSelectedSlotIndex(holderStack) == slotIndex) {
            holderStack.remove(ModDataComponents.SELECTED_ATTACHMENT_SLOT_INDEX);
        }

        return Optional.of(attachmentStack);
    }

    static void updateAttachment(ItemStack holderStack, ItemStack attachmentStack, int slotIndex) {
        TreeMap<Integer, ItemStack> attachments = getAttachments(holderStack);
        if (!attachments.containsKey(slotIndex)) return;

        if (attachmentStack.isEmpty()) {
            attachments.remove(slotIndex);

            if (getSelectedSlotIndex(holderStack) == slotIndex) {
                holderStack.remove(ModDataComponents.SELECTED_ATTACHMENT_SLOT_INDEX);
            }
        } else {
            attachments.put(slotIndex, attachmentStack);
        }

        if (attachments.isEmpty()) {
            holderStack.remove(ModDataComponents.ATTACHMENTS);
        } else {
            holderStack.set(ModDataComponents.ATTACHMENTS, attachments);
        }
    }

    static TreeMap<Integer, ItemStack> getAttachments(ItemStack itemStack) {
        return new TreeMap<>(itemStack.getOrDefault(ModDataComponents.ATTACHMENTS, new TreeMap<>()));
    }

    static int getSelectedSlotIndex(ItemStack itemStack) {
        int storedSelectedSlotIndex = itemStack.getOrDefault(ModDataComponents.SELECTED_ATTACHMENT_SLOT_INDEX, -1);
        if (storedSelectedSlotIndex != -1) return storedSelectedSlotIndex;

        TreeMap<Integer, ItemStack> attachments = getAttachments(itemStack);
        return attachments.isEmpty() ? -1 : attachments.firstKey();
    }

    default boolean shiftSelectedSlot(ItemStack itemStack, int shiftAmount) {
        TreeMap<Integer, ItemStack> attachments = getAttachments(itemStack);
        if (attachments.size() <= 1) return false;

        int slotIndex = getSelectedSlotIndex(itemStack);
        int slotAmount = getAttachmentSlotSettings().length;

        for (int i = 0; i < Math.abs(shiftAmount); ++i) {
            for (int j = 0; j < slotAmount; ++j) {
                if (shiftAmount > 0) {
                    if (++slotIndex >= slotAmount) slotIndex = 0;
                } else {
                    if (--slotIndex < 0) slotIndex = slotAmount - 1;
                }

                if (attachments.containsKey(slotIndex)) {
                    itemStack.set(ModDataComponents.SELECTED_ATTACHMENT_SLOT_INDEX, slotIndex);
                    break;
                }
            }
        }
        return true;
    }

    default boolean attachmentHolderStackedOnOther(@NotNull ItemStack itemStack, @NotNull Slot slot, @NotNull ClickAction clickAction, @NotNull Player player) {
        if (clickAction == ClickAction.SECONDARY) {
            if (slot.getItem().isEmpty()) {
                Optional<ItemStack> removedAttachment = tryDetachItem(true, itemStack, player);
                if (removedAttachment.isPresent()) {
                    slot.safeInsert(removedAttachment.get());
                    return true;
                }
                return false;
            }
            return tryAttachItem(itemStack, slot.getItem(), player, false);
        }

        return false;
    }

    default boolean otherStackedOnAttachmentHolder(@NotNull ItemStack itemStack, @NotNull ItemStack possibleAttachment, @NotNull Slot slot, @NotNull ClickAction clickAction, @NotNull Player player, @NotNull SlotAccess slotAccess) {
        if (clickAction == ClickAction.SECONDARY && slot.allowModification(player)) {
            if (possibleAttachment.isEmpty()) {
                Optional<ItemStack> removedAttachment = tryDetachItem(false, itemStack, player);
                if (removedAttachment.isPresent()) {
                    slotAccess.set(removedAttachment.get());
                    return true;
                }
                return false;
            }
            return tryAttachItem(itemStack, possibleAttachment, player, false);
        }

        return false;
    }

    default ItemAttributeModifiers getAttributeModifiers(ItemAttributeModifiers modifiers, ItemStack itemStack) {
        getAttachments(itemStack).forEach((attachmentSlotIndex, attachmentStack) -> {
            AttachmentSlotSettings slotSettings = getAttachmentSlotSettings()[attachmentSlotIndex];
            if (slotSettings.isStorageSlot() || !(attachmentStack.getItem() instanceof AttachmentItem item)) return;

            for (ItemAttributeModifiers.Entry attachmentEntry : item.getAttributeModifiers(slotSettings, attachmentStack, itemStack, attachmentSlotIndex).modifiers()) {
                boolean addNewModifier = true;

                AttributeModifier attachmentModifier = attachmentEntry.modifier();
                Holder<Attribute> attribute = attachmentEntry.attribute();

                for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
                    if (entry.attribute() != attribute) continue;

                    AttributeModifier modifier = entry.modifier();

                    if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE && attachmentModifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                        modifiers.modifiers().remove(entry);
                        modifiers.modifiers().add(new ItemAttributeModifiers.Entry(attribute, new AttributeModifier(modifier.id(), modifier.amount() + attachmentModifier.amount(), AttributeModifier.Operation.ADD_VALUE), entry.slot()));
                        addNewModifier = false;
                        break;
                    } else if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE && attachmentModifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                        modifiers.modifiers().remove(entry);
                        modifiers.modifiers().add(new ItemAttributeModifiers.Entry(attribute, new AttributeModifier(modifier.id(), modifier.amount() + attachmentModifier.amount(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE), entry.slot()));
                        addNewModifier = false;
                        break;
                    }
                }

                if (addNewModifier)
                    modifiers.modifiers().add(new ItemAttributeModifiers.Entry(
                            attribute,
                            new AttributeModifier(
                                    ResourceLocation.fromNamespaceAndPath(AttachmentLib.MOD_ID,
                                            UUID.nameUUIDFromBytes((attachmentEntry.slot() + ":" + attachmentSlotIndex + ":" + attribute + ":" + attachmentModifier).getBytes(StandardCharsets.UTF_8)).toString()),
                                    attachmentModifier.amount(),
                                    attachmentModifier.operation()),
                            attachmentEntry.slot()));
            }
        });
        return modifiers;
    }

    default void attachmentHolderInventoryTick(@NotNull ItemStack itemStack, @NotNull Level level, @NotNull Entity entity, int slotIndex, boolean selected) {
        getAttachments(itemStack).forEach((attachmentSlotIndex, attachment) -> {
            if (attachment.getItem() instanceof AttachmentItem attachmentItem) {
                if (getAttachmentSlotSettings()[attachmentSlotIndex].isStorageSlot()) {
                    attachmentItem.attachmentStorageTick(attachment, itemStack, attachmentSlotIndex, level, entity);
                } else {
                    attachmentItem.attachmentTick(attachment, itemStack, attachmentSlotIndex, level, entity);
                }
            }
        });
    }

    default <T extends LivingEntity> void damageAttachments(@NotNull ItemStack holderStack, int amount, @Nullable T entity, @NotNull Consumer<Item> onBroken) {
        if (entity == null) return;

        getAttachments(holderStack).forEach((slotIndex, attachmentStack) -> {
            AttachmentSlotSettings slotSettings = getAttachmentSlotSettings()[slotIndex];
            if (!slotSettings.isStorageSlot()) {
                attachmentStack.hurtAndBreak(amount, (ServerLevel) entity.level(), entity, onBroken);

                if (attachmentStack.getItem() instanceof AttachmentItem item)
                    item.onAttachmentBreak(slotSettings, attachmentStack, holderStack, slotIndex, entity);

                updateAttachment(holderStack, attachmentStack, slotIndex);
            }
        });
    }

    static AttachmentHolderArmorModel<?> getArmorModel(Model baseModel, LivingEntity livingEntity, ItemStack itemStack, EquipmentSlot equipmentSlot) {
        Map<ItemStack, AttachmentRenderer> attachments = new HashMap<>();

        if (itemStack.getItem() instanceof AttachmentHolderItem holderItem) {
            AttachmentHolderItem.getAttachments(itemStack).forEach((slotIndex, attachmentStack) -> {
                AttachmentSlotSettings slotSettings = holderItem.getAttachmentSlotSettings()[slotIndex];

                if (!slotSettings.isStorageSlot()) {
                    AttachmentRendererRegistry.getRenderer(attachmentStack.getItem())
                            .ifPresent(renderer -> attachments.put(attachmentStack, renderer));
                }
            });
        }

        return new AttachmentHolderArmorModel<>(baseModel, livingEntity, attachments);
    }
}
