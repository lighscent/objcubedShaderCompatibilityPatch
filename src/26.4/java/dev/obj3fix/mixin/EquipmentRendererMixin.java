package dev.obj3fix.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.obj3fix.ArmorRenderer;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentRendererMixin {
    @Shadow @Final private EquipmentAssetManager equipmentAssets;
    @Unique private final ArmorRenderer obj3$renderer = new ArmorRenderer();

    @Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)I",
            at = @At("HEAD"), cancellable = true)
    private <S> void obj3$render(EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset,
            Model<? super S> model, S state, ItemStack stack, PoseStack poses,
            SubmitNodeCollector collector, int light, Identifier playerTexture, int outline, int order,
            CallbackInfoReturnable<Integer> callback) {
        int next = obj3$renderer.render(type, equipmentAssets.get(asset), model, state, stack, poses,
                collector, light, stack.hasFoil(), order);
        if (next != order) {
            callback.setReturnValue(next);
        }
    }
}
