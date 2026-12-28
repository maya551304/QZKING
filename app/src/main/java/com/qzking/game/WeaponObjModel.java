package com.qzking.game;

import android.content.Context;
import android.graphics.Color;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lightweight OBJ/MTL loader for QZKING's OpenGL ES 2.0 renderer.
 * Supports v, vn, f (including negative indices), o/g, usemtl and MTL Kd/d.
 * Faces are triangulated on load and converted to interleaved position/normal data.
 */
public final class WeaponObjModel {
    private WeaponObjModel() {}

    public static final class Part {
        public final String objectName;
        public final String materialName;
        public final FloatBuffer vertices;
        public final int vertexCount;
        public final int color;

        Part(String objectName, String materialName, FloatBuffer vertices,
             int vertexCount, int color) {
            this.objectName = objectName;
            this.materialName = materialName;
            this.vertices = vertices;
            this.vertexCount = vertexCount;
            this.color = color;
        }
    }

    public static final class Model {
        public final List<Part> parts;
        public final String source;

        Model(List<Part> parts, String source) {
            this.parts = parts;
            this.source = source;
        }
    }

    private static final class Builder {
        String objectName = "Default";
        String materialName = "default";
        final ArrayList<Float> data = new ArrayList<>();

        void add(float[] p, float[] n) {
            data.add(p[0]); data.add(p[1]); data.add(p[2]);
            data.add(n[0]); data.add(n[1]); data.add(n[2]);
        }

        Part finish(Map<String, Integer> materials) {
            if (data.isEmpty()) return null;
            ByteBuffer bb = ByteBuffer.allocateDirect(data.size() * 4)
                    .order(ByteOrder.nativeOrder());
            FloatBuffer fb = bb.asFloatBuffer();
            for (Float value : data) fb.put(value);
            fb.position(0);
            int color = materials.containsKey(materialName)
                    ? materials.get(materialName) : fallbackColor(materialName);
            return new Part(objectName, materialName, fb, data.size() / 6, color);
        }
    }

    public static Model load(Context context, String assetPath) throws IOException {
        if (context == null) throw new IOException("Context is null");
        if (assetPath == null || assetPath.trim().isEmpty()) {
            throw new IOException("OBJ asset path is empty");
        }

        String folder = "";
        int slash = assetPath.lastIndexOf('/');
        if (slash >= 0) folder = assetPath.substring(0, slash + 1);

        Map<String, Integer> materials = new LinkedHashMap<>();
        ArrayList<float[]> positions = new ArrayList<>();
        ArrayList<float[]> normals = new ArrayList<>();
        ArrayList<Part> parts = new ArrayList<>();
        Builder current = new Builder();
        String currentObject = "Default";
        String currentMaterial = "default";

        try (InputStream in = context.getAssets().open(assetPath);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] t = line.split("\\s+");
                if (t.length == 0) continue;

                switch (t[0]) {
                    case "mtllib":
                        if (t.length >= 2) loadMtl(context, folder + t[1], materials);
                        break;
                    case "v":
                        if (t.length >= 4) positions.add(new float[]{
                                parseFloat(t[1]), parseFloat(t[2]), parseFloat(t[3])});
                        break;
                    case "vn":
                        if (t.length >= 4) normals.add(normalize(new float[]{
                                parseFloat(t[1]), parseFloat(t[2]), parseFloat(t[3])}));
                        break;
                    case "o":
                    case "g":
                        if (t.length >= 2) {
                            Part p = current.finish(materials);
                            if (p != null) parts.add(p);
                            currentObject = t[1];
                            current = new Builder();
                            current.objectName = currentObject;
                            current.materialName = currentMaterial;
                        }
                        break;
                    case "usemtl":
                        if (t.length >= 2) {
                            Part p = current.finish(materials);
                            if (p != null) parts.add(p);
                            currentMaterial = t[1];
                            current = new Builder();
                            current.objectName = currentObject;
                            current.materialName = currentMaterial;
                        }
                        break;
                    case "f":
                        if (t.length >= 4) {
                            FaceIndex[] face = new FaceIndex[t.length - 1];
                            for (int i = 1; i < t.length; i++) {
                                face[i - 1] = parseFaceIndex(t[i], positions.size(), normals.size());
                            }
                            for (int i = 1; i < face.length - 1; i++) {
                                addTriangle(current, positions, normals,
                                        face[0], face[i], face[i + 1]);
                            }
                        }
                        break;
                    default:
                        // vt, s, l and other optional OBJ records are not needed by this renderer.
                        break;
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Invalid OBJ data in " + assetPath + ": " + e.getMessage(), e);
        }

        Part last = current.finish(materials);
        if (last != null) parts.add(last);
        if (parts.isEmpty()) throw new IOException("OBJ contains no renderable faces: " + assetPath);
        return new Model(parts, assetPath);
    }

    private static void loadMtl(Context context, String path,
                                Map<String, Integer> materials) throws IOException {
        try (InputStream in = context.getAssets().open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
            String name = null;
            float r = 0.5f, g = 0.5f, b = 0.5f, alpha = 1f;
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] t = line.split("\\s+");
                if ("newmtl".equals(t[0]) && t.length >= 2) {
                    if (name != null) materials.put(name, toColor(r, g, b, alpha));
                    name = t[1]; r = g = b = 0.5f; alpha = 1f;
                } else if ("Kd".equals(t[0]) && t.length >= 4) {
                    r = parseFloat(t[1]); g = parseFloat(t[2]); b = parseFloat(t[3]);
                } else if ("d".equals(t[0]) && t.length >= 2) {
                    alpha = clamp(parseFloat(t[1]), 0f, 1f);
                } else if ("Tr".equals(t[0]) && t.length >= 2) {
                    alpha = 1f - clamp(parseFloat(t[1]), 0f, 1f);
                }
            }
            if (name != null) materials.put(name, toColor(r, g, b, alpha));
        }
    }

    private static int toColor(float r, float g, float b, float a) {
        return Color.argb(Math.round(clamp(a, 0f, 1f) * 255f),
                Math.round(clamp(r, 0f, 1f) * 255f),
                Math.round(clamp(g, 0f, 1f) * 255f),
                Math.round(clamp(b, 0f, 1f) * 255f));
    }

    private static int fallbackColor(String material) {
        String m = material == null ? "" : material.toLowerCase(Locale.ROOT);
        if (m.contains("lens")) return 0xFF287C9A;
        if (m.contains("steel_edge")) return 0xFF9AA9B3;
        if (m.contains("steel")) return 0xFF65727D;
        if (m.contains("rubber")) return 0xFF171E23;
        if (m.contains("slide")) return 0xFF343E48;
        return 0xFF252D35;
    }

    private static final class FaceIndex {
        final int position;
        final int normal;
        FaceIndex(int position, int normal) {
            this.position = position; this.normal = normal;
        }
    }

    private static FaceIndex parseFaceIndex(String token, int positionCount, int normalCount) {
        String[] fields = token.split("/", -1);
        int p = parseIndex(fields[0], positionCount);
        int n = -1;
        if (fields.length >= 3 && !fields[2].isEmpty()) n = parseIndex(fields[2], normalCount);
        return new FaceIndex(p, n);
    }

    private static int parseIndex(String value, int count) {
        int index = Integer.parseInt(value);
        if (index > 0) return index - 1;
        if (index < 0) return count + index;
        throw new IllegalArgumentException("OBJ index cannot be zero");
    }

    private static void addTriangle(Builder out, List<float[]> positions,
                                    List<float[]> normals,
                                    FaceIndex ia, FaceIndex ib, FaceIndex ic) {
        float[] a = positions.get(ia.position);
        float[] b = positions.get(ib.position);
        float[] c = positions.get(ic.position);
        float[] faceNormal = faceNormal(a, b, c);
        out.add(a, ia.normal >= 0 ? normals.get(ia.normal) : faceNormal);
        out.add(b, ib.normal >= 0 ? normals.get(ib.normal) : faceNormal);
        out.add(c, ic.normal >= 0 ? normals.get(ic.normal) : faceNormal);
    }

    private static float[] faceNormal(float[] a, float[] b, float[] c) {
        float abx = b[0] - a[0], aby = b[1] - a[1], abz = b[2] - a[2];
        float acx = c[0] - a[0], acy = c[1] - a[1], acz = c[2] - a[2];
        return normalize(new float[]{
                aby * acz - abz * acy,
                abz * acx - abx * acz,
                abx * acy - aby * acx});
    }

    private static float[] normalize(float[] v) {
        float len = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (len < 0.000001f) return new float[]{0f, 1f, 0f};
        return new float[]{v[0] / len, v[1] / len, v[2] / len};
    }

    private static float parseFloat(String s) {
        return Float.parseFloat(s);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
