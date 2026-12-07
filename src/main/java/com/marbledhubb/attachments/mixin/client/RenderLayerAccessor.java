package com.marbledhubb.attachments.mixin.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@OnlyIn(Dist.CLIENT)
@Mixin(RenderLayer.class)
public interface RenderLayerAccessor<T extends Entity, M extends EntityModel<T>> {
    @Accessor("renderer")
    RenderLayerParent<T, M> getRenderer();
}
