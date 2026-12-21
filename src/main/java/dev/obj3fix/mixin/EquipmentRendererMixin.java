package dev.obj3fix.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.obj3fix.ArmorDecoder;
import dev.obj3fix.DecodedArmorModel;
import dev.obj3fix.DecodedLayer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentRendererMixin {
    @Shadow @Final private EquipmentAssetManager equipmentAssets;
    @Unique private ResourceManager obj3$resources;
    @Unique private final Map<Identifier, DecodedLayer> obj3$decoded = new HashMap<>();
    @Unique private final Map<Model<?>, Map<Identifier, DecodedArmorModel<?>>> obj3$models =
            new IdentityHashMap<>();

    @Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At("HEAD"), cancellable = true)
    private <S> void obj3$render(EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset,
            Model<? super S> model, S state, ItemStack stack, PoseStack poses,
            SubmitNodeCollector collector, int light, Identifier playerTexture, int outline, int order,
            CallbackInfo callback) {
        if (type != EquipmentClientInfo.LayerType.HUMANOID
                && type != EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS) {
            return;
        }
        var equipment = stack.get(DataComponents.EQUIPPABLE);
        if (equipment == null || !equipment.slot().isArmor()) {
            return;
        }
        var slot = equipment.slot();
        obj3$refreshCache(Minecraft.getInstance().getResourceManager());
        var layers = equipmentAssets.get(asset).getLayers(type);
        var textures = new ArrayList<Identifier>(layers.size());
        for (var layer : layers) {
            if (layer.usePlayerTexture()) {
                return;
            }
            var texture = layer.getTextureLocation(type);
            var decoded = obj3$decoded.computeIfAbsent(texture, this::obj3$decode);
            if (decoded == DecodedLayer.TRANSPARENT) {
                continue;
            }
            if (decoded.quads().isEmpty() || !DecodedArmorModel.supports(model, decoded.quads())) {
                return;
            }
            textures.add(texture);
        }
        if (textures.isEmpty()) {
            return;
        }
        var variants = obj3$models.computeIfAbsent(model, key -> new HashMap<>());
        for (var texture : textures) {
            @SuppressWarnings("unchecked")
            var decoded = (DecodedArmorModel<S>) variants.computeIfAbsent(texture,
                    key -> new DecodedArmorModel<>(model, obj3$decoded.get(key).quads()));
            collector.order(order++).submitCustomGeometry(poses,
                    RenderTypes.armorCutoutNoCull(obj3$decoded.get(texture).albedo()), (pose, consumer) -> {
                        var stackPoses = new PoseStack();
                        stackPoses.last().set(pose);
                        decoded.render(state, slot, stackPoses, consumer, light);
                    });
        }
        callback.cancel();
    }

    @Unique
    private void obj3$refreshCache(ResourceManager resources) {
        if (obj3$resources != resources) {
            obj3$resources = resources;
            obj3$decoded.values().forEach(layer -> {
                if (layer.albedo() != null) {
                    Minecraft.getInstance().getTextureManager().release(layer.albedo());
                }
            });
            obj3$decoded.clear();
            obj3$models.clear();
        }
    }

    @Unique
    private DecodedLayer obj3$decode(Identifier texture) {
        try (var stream = obj3$resources.open(texture); var image = NativeImage.read(stream)) {
            if (ArmorDecoder.isTransparent(image)) {
                return DecodedLayer.TRANSPARENT;
            }
            var layer = ArmorDecoder.decode(image);
            if (layer != null) {
                var id = Identifier.fromNamespaceAndPath("obj3_shaders_fix",
                        texture.getNamespace() + "/" + texture.getPath());
                Minecraft.getInstance().getTextureManager().register(id,
                        new DynamicTexture(() -> id.toString(), layer.albedo()));
                return new DecodedLayer(id, layer.quads());
            }
        } catch (IOException | RuntimeException ignored) {
            return DecodedLayer.UNSUPPORTED;
        }
        return DecodedLayer.UNSUPPORTED;
    }
}
