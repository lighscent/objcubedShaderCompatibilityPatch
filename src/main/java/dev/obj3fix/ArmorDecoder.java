package dev.obj3fix;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;

public final class ArmorDecoder {
    private static final int MARKER = 0xfd0c2238;
    private static final int[] FACE_COLUMNS = {8, 11, 14, 17};

    private ArmorDecoder() {}

    record Vertex(float x, float y, float z, float u, float v) {}
    public record Quad(int part, List<Vertex> vertices) {}

    public record Layer(List<Quad> quads, NativeImage albedo) {}

    public static boolean isTransparent(NativeImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getPixel(x, y) >>> 24) != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    public static Layer decode(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width < 23 || height < 2 || image.getPixel(0, 0) != MARKER) {
            return null;
        }
        int size = image.getPixel(1, 0);
        int count = image.getPixel(2, 0);
        int frames = image.getPixel(3, 0);
        int rows = image.getPixel(5, 0);
        int extra = image.getPixel(7, 0);
        int frameHeight = ((size & 255) << 8) | ((extra >> 16) & 255);
        long vertices = ((long) rgb(count) << 8) | ((extra >> 8) & 255);
        int boxes = image.getPixel(8, 0) >>> 24;
        if (((size >> 8) & 65535) != width || vertices < 4 || vertices > 262140
                || vertices % 4 != 0 || boxes < 1 || boxes > 3
                || rgb(frames) != 1 || (frames >>> 24) != 1 || frameHeight < 1) {
            return null;
        }
        int textureRow = 2 + ((int) vertices / 4 + width - 1) / width;
        int positionRow = textureRow + frameHeight;
        int uvRow = positionRow + ((rows >> 8) & 65535);
        int indexRow = uvRow + (((rows & 255) << 8) | (extra & 255));
        if (uvRow <= positionRow || indexRow <= uvRow || indexRow >= height
                || 2L * vertices > (long) (height - indexRow) * width) {
            return null;
        }
        var quads = new ArrayList<Quad>();
        for (int box = 0; box < boxes; box++) {
            int part = image.getPixel(8 + box, 0) & 255;
            for (int column : FACE_COLUMNS) {
                int face = (image.getPixel(column + box, 0) >> 8) & 65535;
                if (face == 65535) {
                    continue;
                }
                if (4L * face >= vertices || part > 7) {
                    return null;
                }
                var corners = new ArrayList<Vertex>(4);
                for (int corner = 0; corner < 4; corner++) {
                    int index = (face * 4 + corner) * 2;
                    int position = rgb(pixel(image, indexRow, index));
                    int uv = rgb(pixel(image, indexRow, index + 1));
                    if (3L * position + 2 >= (long) (uvRow - positionRow) * width
                            || 2L * uv + 1 >= (long) (indexRow - uvRow) * width) {
                        return null;
                    }
                    int positionOffset = position * 3;
                    int uvOffset = uv * 2;
                    float u = (pixel(image, uvRow, uvOffset) & 65535) / 65535.0f;
                    float v = (pixel(image, uvRow, uvOffset + 1) & 65535) / 65535.0f;
                    corners.add(new Vertex(coordinate(image, positionRow, positionOffset),
                            coordinate(image, positionRow, positionOffset + 1) + 8.0f,
                            coordinate(image, positionRow, positionOffset + 2), u, v));
                }
                quads.add(new Quad(part, List.copyOf(corners)));
            }
        }
        if (quads.isEmpty()) {
            return null;
        }
        var albedo = new NativeImage(width, frameHeight, false);
        for (int y = 0; y < frameHeight; y++) {
            for (int x = 0; x < width; x++) {
                albedo.setPixel(x, y, image.getPixel(x, textureRow + y));
            }
        }
        return new Layer(List.copyOf(quads), albedo);
    }

    private static int pixel(NativeImage image, int row, int i) {
        return image.getPixel(i % image.getWidth(), row + i / image.getWidth());
    }

    private static int rgb(int argb) {
        return argb & 0xffffff;
    }

    private static float coordinate(NativeImage image, int row, int i) {
        return (rgb(pixel(image, row, i)) - 8388608) / 4096.0f;
    }
}
