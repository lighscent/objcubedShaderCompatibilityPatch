package dev.obj3fix;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;

public final class ArmorRenderer {
    private ResourceManager resources;
    private final Map<Identifier, DecodedLayer> layersByTexture = new HashMap<>();
    private final Map<Model<?>, Map<Identifier, DecodedArmorModel<?>>> models =
            new IdentityHashMap<>();

    public <S> int render(EquipmentClientInfo.LayerType type, EquipmentClientInfo equipment,
            Model<? super S> model, S state, ItemStack stack, PoseStack poses,
            SubmitNodeCollector collector, int light, boolean glint, int order) {
        if (type != EquipmentClientInfo.LayerType.HUMANOID
                && type != EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS) {
            return order;
        }
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null || !equippable.slot().isArmor()) {
            return order;
        }
        var slot = equippable.slot();
        refreshCache(Minecraft.getInstance().getResourceManager());
        var layers = equipment.getLayers(type);
        var textures = new ArrayList<Identifier>(layers.size());
        for (var layer : layers) {
            if (layer.usePlayerTexture()) {
                return order;
            }
            var texture = layer.getTextureLocation(type);
            var decoded = layersByTexture.computeIfAbsent(texture, this::decode);
            if (decoded == DecodedLayer.TRANSPARENT) {
                continue;
            }
            if (decoded.quads().isEmpty() || !DecodedArmorModel.supports(model, decoded.quads())) {
                return order;
            }
            textures.add(texture);
        }
        if (textures.isEmpty()) {
            return order;
        }
        var variants = models.computeIfAbsent(model, key -> new HashMap<>());
        var renderGlint = glint;
        for (var texture : textures) {
            @SuppressWarnings("unchecked")
            var decoded = (DecodedArmorModel<S>) variants.computeIfAbsent(texture,
                    key -> new DecodedArmorModel<>(model, layersByTexture.get(key).quads()));
            var albedo = layersByTexture.get(texture).albedo();
            var renderType = renderGlint
                    ? RenderTypes.armorCutoutNoCullGlint(albedo)
                    : RenderTypes.armorCutoutNoCull(albedo);
            collector.order(order++).submitCustomGeometry(poses, renderType, (pose, consumer) -> {
                var stackPoses = new PoseStack();
                stackPoses.last().set(pose);
                decoded.render(state, slot, stackPoses, consumer, light);
            });
            renderGlint = false;
        }
        return order;
    }

    private void refreshCache(ResourceManager resources) {
        if (this.resources != resources) {
            this.resources = resources;
            layersByTexture.values().forEach(layer -> {
                if (layer.albedo() != null) {
                    Minecraft.getInstance().getTextureManager().release(layer.albedo());
                }
            });
            layersByTexture.clear();
            models.clear();
        }
    }

    private DecodedLayer decode(Identifier texture) {
        try (var stream = resources.open(texture); var image = NativeImage.read(stream)) {
            if (ArmorDecoder.isTransparent(image)) {
                return DecodedLayer.TRANSPARENT;
            }
            var layer = ArmorDecoder.decode(image);
            if (layer != null) {
                var id = Identifier.fromNamespaceAndPath("obj3_shaders_fix",
                        texture.getNamespace() + "/" + texture.getPath());
                ArmorTexture.register(id, layer.albedo());
                return new DecodedLayer(id, layer.quads());
            }
        } catch (IOException | RuntimeException ignored) {
            return DecodedLayer.UNSUPPORTED;
        }
        return DecodedLayer.UNSUPPORTED;
    }
}
