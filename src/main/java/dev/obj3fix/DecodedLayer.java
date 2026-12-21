package dev.obj3fix;

import java.util.List;
import net.minecraft.resources.Identifier;

public record DecodedLayer(Identifier albedo, List<ArmorDecoder.Quad> quads) {
    public static final DecodedLayer TRANSPARENT = new DecodedLayer(null, List.of());
    public static final DecodedLayer UNSUPPORTED = new DecodedLayer(null, List.of());
}
