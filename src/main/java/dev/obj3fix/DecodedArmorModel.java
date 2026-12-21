package dev.obj3fix;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Vector3f;

public final class DecodedArmorModel<S> {
    private static final List<String> PARTS = List.of(
            "body", "head", "right_arm", "left_arm", "right_leg", "left_leg", "right_leg", "left_leg");

    private record Face(int index, ModelPart part, ModelPart.Vertex[] vertices, Vector3f normal) {}

    private final Model<? super S> source;
    private final List<Face> faces;

    public DecodedArmorModel(Model<? super S> source, List<ArmorDecoder.Quad> quads) {
        this.source = source;
        var lookup = source.root().createPartLookup();
        var faces = new ArrayList<Face>(quads.size());
        for (var quad : quads) {
            var vertices = localVertices(quad);
            var normal = difference(vertices[0], vertices[1]).cross(difference(vertices[0], vertices[2]));
            if (normal.lengthSquared() >= 1.0e-8f) {
                var part = lookup.apply(PARTS.get(quad.part()));
                faces.add(new Face(quad.part(), part, vertices, normal.normalize()));
            }
        }
        this.faces = List.copyOf(faces);
    }

    private static boolean matchesSlot(int part, EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> part == 1;
            case CHEST -> part == 0 || part == 2 || part == 3;
            case LEGS -> part == 0 || part == 4 || part == 5;
            case FEET -> part == 6 || part == 7;
            default -> false;
        };
    }

    public void render(S state, EquipmentSlot slot, PoseStack poses, VertexConsumer consumer, int light) {
        source.setupAnim(state);
        source.root().translateAndRotate(poses);
        for (var face : faces) {
            if (!matchesSlot(face.index(), slot) || !face.part().visible) {
                continue;
            }
            poses.pushPose();
            face.part().translateAndRotate(poses);
            var pose = poses.last();
            var normal = face.normal();
            for (var vertex : face.vertices()) {
                consumer.addVertex(pose, vertex.worldX(), vertex.worldY(), vertex.worldZ())
                        .setColor(-1)
                        .setUv(vertex.u(), vertex.v())
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pose, normal.x, normal.y, normal.z);
            }
            poses.popPose();
        }
    }

    private static ModelPart.Vertex[] localVertices(ArmorDecoder.Quad quad) {
        int part = quad.part();
        float shoulderX = part == 2 ? -1 : part == 3 ? 1 : 0;
        float shoulderY = part == 2 || part == 3 ? -2 : 0;
        var vertices = new ModelPart.Vertex[4];
        for (int i = 0; i < vertices.length; i++) {
            var point = quad.vertices().get(i);
            vertices[i] = new ModelPart.Vertex(-point.x() + shoulderX,
                    -point.y() + shoulderY, point.z(), point.u(), point.v());
        }
        return vertices;
    }

    public static boolean supports(Model<?> source, List<ArmorDecoder.Quad> quads) {
        var lookup = source.root().createPartLookup();
        return quads.stream().allMatch(quad -> lookup.apply(PARTS.get(quad.part())) != null);
    }

    private static Vector3f difference(ModelPart.Vertex from, ModelPart.Vertex to) {
        return new Vector3f(to.x() - from.x(), to.y() - from.y(), to.z() - from.z());
    }
}
