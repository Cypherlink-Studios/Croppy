package dev.darkblade.croppy.platform.paper.resourcepack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Lightweight pure-Java software isometric renderer for Minecraft/Blockbench 3D JSON models
 * containing {@code elements}. Renders multi-cuboid models (such as 3D stations and cookware
 * using UV atlas textures) into crisp 16x16 inventory-style icons with z-buffering, UV mapping,
 * and Minecraft-style directional face shading.
 */
public final class ModelIsometricRenderer {

    private static final int RENDER_SIZE = 32; // 2x supersampled, downsampled to 16x16
    private static final int OUTPUT_SIZE = PreviewIconResolver.ICON_SIZE;

    private ModelIsometricRenderer() {}

    /**
     * Renders a Blockbench/Minecraft 3D model JSON into a 16x16 ARGB icon if it declares
     * {@code elements}, or returns {@code null} if the JSON is not a 3D cuboid model.
     *
     * @param modelJson     raw JSON content of the model file
     * @param textureLoader callback resolving a texture reference (e.g. {@code croppy:block/skillet}) to a {@link BufferedImage}
     * @return 16x16 rendered icon, or {@code null} if no renderable 3D elements are present
     */
    public static BufferedImage render(String modelJson, Function<String, BufferedImage> textureLoader) {
        if (modelJson == null || modelJson.isBlank() || textureLoader == null) {
            return null;
        }
        JsonObject root;
        try {
            JsonElement parsed = JsonParser.parseString(modelJson);
            if (!parsed.isJsonObject()) {
                return null;
            }
            root = parsed.getAsJsonObject();
        } catch (Exception ignored) {
            return null;
        }

        if (!root.has("elements") || !root.get("elements").isJsonArray()) {
            return null;
        }
        JsonArray elements = root.getAsJsonArray("elements");
        if (elements.isEmpty()) {
            return null;
        }

        Map<String, String> textureVars = parseTextures(root);
        Map<String, BufferedImage> loadedTextures = new HashMap<>();

        // GUI camera orientation: default Minecraft isometric GUI [30, 225, 0]
        double guiRotX = 30.0;
        double guiRotY = 225.0;
        double guiRotZ = 0.0;
        if (root.has("display") && root.get("display").isJsonObject()) {
            JsonObject display = root.getAsJsonObject("display");
            if (display.has("gui") && display.get("gui").isJsonObject()) {
                JsonObject gui = display.getAsJsonObject("gui");
                if (gui.has("rotation") && gui.get("rotation").isJsonArray()) {
                    JsonArray rot = gui.getAsJsonArray("rotation");
                    if (rot.size() == 3) {
                        guiRotX = rot.get(0).getAsDouble();
                        guiRotY = rot.get(1).getAsDouble();
                        guiRotZ = rot.get(2).getAsDouble();
                    }
                }
            }
        }

        List<ProjectedQuad> quads = new ArrayList<>();
        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;

        for (JsonElement elemEl : elements) {
            if (!elemEl.isJsonObject()) {
                continue;
            }
            JsonObject elem = elemEl.getAsJsonObject();
            double[] from = readVec3(elem, "from");
            double[] to = readVec3(elem, "to");
            if (from == null || to == null || !elem.has("faces") || !elem.get("faces").isJsonObject()) {
                continue;
            }

            ElemRotation elemRot = parseElementRotation(elem);
            JsonObject faces = elem.getAsJsonObject("faces");

            for (String faceName : faces.keySet()) {
                JsonElement faceEl = faces.get(faceName);
                if (!faceEl.isJsonObject()) {
                    continue;
                }
                JsonObject face = faceEl.getAsJsonObject();
                String texRef = face.has("texture") ? face.get("texture").getAsString() : null;
                String resolvedTex = resolveTextureVar(texRef, textureVars);
                if (resolvedTex == null) {
                    continue;
                }
                BufferedImage texImg = loadedTextures.computeIfAbsent(resolvedTex, textureLoader);
                if (texImg == null) {
                    continue;
                }

                double[][] verts = buildFaceVertices(faceName, from, to);
                if (verts == null) {
                    continue;
                }

                double[] uv = readUv(face, faceName, from, to);
                int uvRotation = face.has("rotation") ? face.get("rotation").getAsInt() : 0;
                double[][] uvs = buildFaceUvs(uv, uvRotation);

                // Transform vertices into view space
                double[][] projected = new double[4][3];
                for (int i = 0; i < 4; i++) {
                    double[] p = verts[i];
                    if (elemRot != null) {
                        p = rotatePoint(p, elemRot.origin, elemRot.axis, elemRot.angle);
                    }
                    // Center around block center (8, 8, 8)
                    double cx = p[0] - 8.0;
                    double cy = p[1] - 8.0;
                    double cz = p[2] - 8.0;

                    double[] v = applyGuiRotation(cx, cy, cz, guiRotX, guiRotY, guiRotZ);
                    projected[i] = v;
                    minX = Math.min(minX, v[0]);
                    maxX = Math.max(maxX, v[0]);
                    minY = Math.min(minY, v[1]);
                    maxY = Math.max(maxY, v[1]);
                }

                float shade = faceShade(faceName);
                quads.add(new ProjectedQuad(projected, uvs, texImg, shade));
            }
        }

        if (quads.isEmpty() || !Double.isFinite(minX)) {
            return null;
        }

        // Fit projected bounds cleanly into RENDER_SIZE with 1px supersampled margin (so it fills 14-15px of the 16x16 slot)
        double spanX = Math.max(maxX - minX, 1e-4);
        double spanY = Math.max(maxY - minY, 1e-4);
        double margin = 2.0;
        double scale = Math.min((RENDER_SIZE - 2.0 * margin) / spanX, (RENDER_SIZE - 2.0 * margin) / spanY);
        double centerX = (minX + maxX) * 0.5;
        double centerY = (minY + maxY) * 0.5;

        BufferedImage hiRes = new BufferedImage(RENDER_SIZE, RENDER_SIZE, BufferedImage.TYPE_INT_ARGB);
        double[] zBuffer = new double[RENDER_SIZE * RENDER_SIZE];
        Arrays.fill(zBuffer, Double.NEGATIVE_INFINITY);

        for (ProjectedQuad quad : quads) {
            double[][] screen = new double[4][3];
            for (int i = 0; i < 4; i++) {
                screen[i][0] = (quad.verts[i][0] - centerX) * scale + RENDER_SIZE * 0.5;
                screen[i][1] = RENDER_SIZE * 0.5 - (quad.verts[i][1] - centerY) * scale;
                screen[i][2] = quad.verts[i][2];
            }
            rasterizeTriangle(hiRes, zBuffer, screen[0], screen[1], screen[2], quad.uvs[0], quad.uvs[1], quad.uvs[2], quad.texture, quad.shade);
            rasterizeTriangle(hiRes, zBuffer, screen[0], screen[2], screen[3], quad.uvs[0], quad.uvs[2], quad.uvs[3], quad.texture, quad.shade);
        }

        return downsample2x2(hiRes);
    }

    private static void rasterizeTriangle(
            BufferedImage img,
            double[] zBuffer,
            double[] p0, double[] p1, double[] p2,
            double[] uv0, double[] uv1, double[] uv2,
            BufferedImage texture,
            float shade
    ) {
        int minPx = Math.max(0, (int) Math.floor(Math.min(p0[0], Math.min(p1[0], p2[0]))));
        int maxPx = Math.min(RENDER_SIZE - 1, (int) Math.ceil(Math.max(p0[0], Math.max(p1[0], p2[0]))));
        int minPy = Math.max(0, (int) Math.floor(Math.min(p0[1], Math.min(p1[1], p2[1]))));
        int maxPy = Math.min(RENDER_SIZE - 1, (int) Math.ceil(Math.max(p0[1], Math.max(p1[1], p2[1]))));

        double denom = (p1[1] - p2[1]) * (p0[0] - p2[0]) + (p2[0] - p1[0]) * (p0[1] - p2[1]);
        if (Math.abs(denom) < 1e-6) {
            return;
        }

        int texW = texture.getWidth();
        int texH = texture.getHeight();
        // If animated texture strip, sample top square frame
        int effectiveTexH = (texH > texW && texH % texW == 0) ? texW : texH;

        for (int py = minPy; py <= maxPy; py++) {
            double y = py + 0.5;
            for (int px = minPx; px <= maxPx; px++) {
                double x = px + 0.5;
                double w0 = ((p1[1] - p2[1]) * (x - p2[0]) + (p2[0] - p1[0]) * (y - p2[1])) / denom;
                double w1 = ((p2[1] - p0[1]) * (x - p2[0]) + (p0[0] - p2[0]) * (y - p2[1])) / denom;
                double w2 = 1.0 - w0 - w1;
                if (w0 < -1e-4 || w1 < -1e-4 || w2 < -1e-4) {
                    continue;
                }

                double z = w0 * p0[2] + w1 * p1[2] + w2 * p2[2];
                int idx = py * RENDER_SIZE + px;
                if (z <= zBuffer[idx]) {
                    continue;
                }

                double u = w0 * uv0[0] + w1 * uv1[0] + w2 * uv2[0];
                double v = w0 * uv0[1] + w1 * uv1[1] + w2 * uv2[1];
                int tx = clamp((int) Math.floor((u / 16.0) * texW), 0, texW - 1);
                int ty = clamp((int) Math.floor((v / 16.0) * effectiveTexH), 0, effectiveTexH - 1);

                int argb = texture.getRGB(tx, ty);
                int alpha = (argb >>> 24) & 0xFF;
                if (alpha < 128) {
                    continue;
                }

                int r = clamp(Math.round(((argb >>> 16) & 0xFF) * shade), 0, 255);
                int g = clamp(Math.round(((argb >>> 8) & 0xFF) * shade), 0, 255);
                int b = clamp(Math.round((argb & 0xFF) * shade), 0, 255);
                zBuffer[idx] = z;
                img.setRGB(px, py, (0xFF << 24) | (r << 16) | (g << 8) | b);
            }
        }
    }

    private static BufferedImage downsample2x2(BufferedImage hiRes) {
        BufferedImage out = new BufferedImage(OUTPUT_SIZE, OUTPUT_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < OUTPUT_SIZE; y++) {
            for (int x = 0; x < OUTPUT_SIZE; x++) {
                int rSum = 0, gSum = 0, bSum = 0, count = 0;
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int argb = hiRes.getRGB(x * 2 + dx, y * 2 + dy);
                        int a = (argb >>> 24) & 0xFF;
                        if (a >= 128) {
                            rSum += (argb >>> 16) & 0xFF;
                            gSum += (argb >>> 8) & 0xFF;
                            bSum += argb & 0xFF;
                            count++;
                        }
                    }
                }
                if (count >= 1) {
                    int a = (count >= 2) ? 255 : 210;
                    int argb = (a << 24) | ((rSum / count) << 16) | ((gSum / count) << 8) | (bSum / count);
                    out.setRGB(x, y, argb);
                }
            }
        }
        return out;
    }

    private static Map<String, String> parseTextures(JsonObject root) {
        Map<String, String> map = new HashMap<>();
        if (root.has("textures") && root.get("textures").isJsonObject()) {
            JsonObject textures = root.getAsJsonObject("textures");
            for (String key : textures.keySet()) {
                JsonElement val = textures.get(key);
                if (val.isJsonPrimitive()) {
                    map.put(key, val.getAsString());
                }
            }
        }
        return map;
    }

    private static String resolveTextureVar(String ref, Map<String, String> vars) {
        if (ref == null || ref.isBlank()) {
            return null;
        }
        String current = ref.trim();
        for (int depth = 0; depth < 8 && current.startsWith("#"); depth++) {
            String next = vars.get(current.substring(1));
            if (next == null) {
                return null;
            }
            current = next.trim();
        }
        return current.startsWith("#") ? null : current;
    }

    private static double[] readVec3(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return null;
        }
        JsonArray arr = obj.getAsJsonArray(key);
        if (arr.size() != 3) {
            return null;
        }
        return new double[]{arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble()};
    }

    private static ElemRotation parseElementRotation(JsonObject elem) {
        if (!elem.has("rotation") || !elem.get("rotation").isJsonObject()) {
            return null;
        }
        JsonObject rot = elem.getAsJsonObject("rotation");
        double[] origin = readVec3(rot, "origin");
        if (origin == null || !rot.has("axis") || !rot.has("angle")) {
            return null;
        }
        double angle = rot.get("angle").getAsDouble();
        if (Math.abs(angle) < 1e-6) {
            return null;
        }
        return new ElemRotation(origin, rot.get("axis").getAsString(), angle);
    }

    private static double[] rotatePoint(double[] p, double[] origin, String axis, double angleDeg) {
        double rad = Math.toRadians(angleDeg);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double x = p[0] - origin[0];
        double y = p[1] - origin[1];
        double z = p[2] - origin[2];
        double rx = x, ry = y, rz = z;
        switch (axis) {
            case "x" -> {
                ry = y * cos - z * sin;
                rz = y * sin + z * cos;
            }
            case "y" -> {
                rx = x * cos + z * sin;
                rz = -x * sin + z * cos;
            }
            case "z" -> {
                rx = x * cos - y * sin;
                ry = x * sin + y * cos;
            }
            default -> {
            }
        }
        return new double[]{rx + origin[0], ry + origin[1], rz + origin[2]};
    }

    private static double[] applyGuiRotation(double x, double y, double z, double rotXDeg, double rotYDeg, double rotZDeg) {
        // Apply Y rotation first, then X, then Z (matches Minecraft GUI item display transform)
        double ry = Math.toRadians(rotYDeg);
        double cosY = Math.cos(ry), sinY = Math.sin(ry);
        double x1 = x * cosY + z * sinY;
        double y1 = y;
        double z1 = -x * sinY + z * cosY;

        double rx = Math.toRadians(rotXDeg);
        double cosX = Math.cos(rx), sinX = Math.sin(rx);
        double x2 = x1;
        double y2 = y1 * cosX - z1 * sinX;
        double z2 = y1 * sinX + z1 * cosX;

        if (Math.abs(rotZDeg) > 1e-6) {
            double rz = Math.toRadians(rotZDeg);
            double cosZ = Math.cos(rz), sinZ = Math.sin(rz);
            double x3 = x2 * cosZ - y2 * sinZ;
            double y3 = x2 * sinZ + y2 * cosZ;
            return new double[]{x3, y3, z2};
        }
        return new double[]{x2, y2, z2};
    }

    /**
     * Returns 4 vertices of the specified cube face in TL, TR, BR, BL order matching Minecraft UV space.
     */
    private static double[][] buildFaceVertices(String face, double[] f, double[] t) {
        double x1 = f[0], y1 = f[1], z1 = f[2];
        double x2 = t[0], y2 = t[1], z2 = t[2];
        return switch (face) {
            case "north" -> new double[][]{{x2, y2, z1}, {x1, y2, z1}, {x1, y1, z1}, {x2, y1, z1}};
            case "south" -> new double[][]{{x1, y2, z2}, {x2, y2, z2}, {x2, y1, z2}, {x1, y1, z2}};
            case "west"  -> new double[][]{{x1, y2, z1}, {x1, y2, z2}, {x1, y1, z2}, {x1, y1, z1}};
            case "east"  -> new double[][]{{x2, y2, z2}, {x2, y2, z1}, {x2, y1, z1}, {x2, y1, z2}};
            case "up"    -> new double[][]{{x1, y2, z1}, {x2, y2, z1}, {x2, y2, z2}, {x1, y2, z2}};
            case "down"  -> new double[][]{{x1, y1, z2}, {x2, y1, z2}, {x2, y1, z1}, {x1, y1, z1}};
            default -> null;
        };
    }

    private static double[] readUv(JsonObject face, String faceName, double[] f, double[] t) {
        if (face.has("uv") && face.get("uv").isJsonArray()) {
            JsonArray arr = face.getAsJsonArray("uv");
            if (arr.size() == 4) {
                return new double[]{
                        arr.get(0).getAsDouble(),
                        arr.get(1).getAsDouble(),
                        arr.get(2).getAsDouble(),
                        arr.get(3).getAsDouble()
                };
            }
        }
        // Default Minecraft auto-UV projection when omitted
        return switch (faceName) {
            case "up", "down" -> new double[]{f[0], f[2], t[0], t[2]};
            case "north", "south" -> new double[]{f[0], 16.0 - t[1], t[0], 16.0 - f[1]};
            default -> new double[]{f[2], 16.0 - t[1], t[2], 16.0 - f[1]};
        };
    }

    private static double[][] buildFaceUvs(double[] uv, int rotationDeg) {
        double u1 = uv[0], v1 = uv[1], u2 = uv[2], v2 = uv[3];
        double[][] base = new double[][]{{u1, v1}, {u2, v1}, {u2, v2}, {u1, v2}};
        int steps = Math.floorMod(rotationDeg / 90, 4);
        if (steps == 0) {
            return base;
        }
        double[][] rotated = new double[4][2];
        for (int i = 0; i < 4; i++) {
            rotated[i] = base[(i + 4 - steps) % 4];
        }
        return rotated;
    }

    private static float faceShade(String faceName) {
        return switch (faceName) {
            case "up" -> 1.0f;
            case "north", "south" -> 0.86f;
            case "east", "west" -> 0.72f;
            case "down" -> 0.58f;
            default -> 0.85f;
        };
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private record ElemRotation(double[] origin, String axis, double angle) {}

    private record ProjectedQuad(double[][] verts, double[][] uvs, BufferedImage texture, float shade) {}
}
