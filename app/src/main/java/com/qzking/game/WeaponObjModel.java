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
 * Supports v, vt, vn, f (including negative indices), o/g, usemtl and MTL Ka/Kd/Ks/Ns/d/Tr.
 * Faces are triangulated on load and converted to interleaved position/normal data and an independent UV/tangent buffer.
 */
public final class WeaponObjModel {
    private WeaponObjModel() {}

    public static final class Part {
        public final String objectName;
        public final String materialName;
        public final FloatBuffer vertices;
        public final FloatBuffer surface; // UV (2) + tangent (4), separate from legacy layout
        public final int vertexCount;
        public final int color;
        public final Material material;

        Part(String objectName, String materialName, FloatBuffer vertices,
             int vertexCount, Material material, FloatBuffer surface) {
            this.objectName = objectName;
            this.materialName = materialName;
            this.vertices = vertices;
            this.surface = surface;
            this.vertexCount = vertexCount;
            this.material = material;
            this.color = material.color;
        }
    }

    /** Static material values; opaque OBJ rendering preserves the existing color API. */
    public static final class Material {
        public final int color;
        public final float ar, ag, ab, sr, sg, sb, shininess;
        Material(int color, float ar, float ag, float ab,
                 float sr, float sg, float sb, float shininess) {
            this.color = color;
            this.ar = ar; this.ag = ag; this.ab = ab;
            this.sr = sr; this.sg = sg; this.sb = sb;
            this.shininess = shininess;
        }

        static Material fallback(String name) {
            int c = fallbackColor(name);
            return new Material(c, Color.red(c)/255f * .24f,
                    Color.green(c)/255f * .24f, Color.blue(c)/255f * .24f,
                    .10f, .10f, .10f, 32f);
        }
    }

    public static final class Model {
        public final List<Part> parts;
        public final String source;

        public int triangleCount() {
            int total = 0;
            for (Part p : parts) total += p.vertexCount / 3;
            return total;
        }

        Model(List<Part> parts, String source) {
            this.parts = parts;
            this.source = source;
        }
    }

    private static final class Builder {
        String objectName = "Default";
        String materialName = "default";
        final ArrayList<Float> data = new ArrayList<>();
        final ArrayList<Float> uvTangent = new ArrayList<>();

        void add(float[] p, float[] n, float[] uv, float[] tangent) {
            data.add(p[0]); data.add(p[1]); data.add(p[2]);
            data.add(n[0]); data.add(n[1]); data.add(n[2]);
            uvTangent.add(uv[0]); uvTangent.add(uv[1]);
            for (float t : tangent) uvTangent.add(t);
        }

        Part finish(Map<String, Material> materials) {
            if (data.isEmpty()) return null;
            ByteBuffer bb = ByteBuffer.allocateDirect(data.size() * 4)
                    .order(ByteOrder.nativeOrder());
            FloatBuffer fb = bb.asFloatBuffer();
            for (Float value : data) fb.put(value);
            fb.position(0);
            Material material = materials.get(materialName);
            if (material == null) material = Material.fallback(materialName);
            FloatBuffer surface = ByteBuffer.allocateDirect(uvTangent.size() * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            for (Float value : uvTangent) surface.put(value);
            surface.position(0);
            return new Part(objectName, materialName, fb, data.size() / 6, material, surface);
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

        Map<String, Material> materials = new LinkedHashMap<>();
        ArrayList<float[]> positions = new ArrayList<>();
        ArrayList<float[]> normals = new ArrayList<>();
        ArrayList<float[]> texcoords = new ArrayList<>();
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
                    case "vt":
                        if (t.length >= 3) texcoords.add(new float[]{
                                parseFloat(t[1]), parseFloat(t[2])});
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
                                face[i - 1] = parseFaceIndex(t[i], positions.size(), texcoords.size(), normals.size());
                            }
                            for (int i = 1; i < face.length - 1; i++) {
                                addTriangle(current, positions, normals, texcoords,
                                        face[0], face[i], face[i + 1]);
                            }
                        }
                        break;
                    default:
                        // Other optional records are not needed by this renderer.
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
                                Map<String, Material> materials) throws IOException {
        try (InputStream in = context.getAssets().open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
            String name = null;
            float r = .5f, g = .5f, b = .5f, alpha = 1f;
            float ar = -1f, ag = -1f, ab = -1f;
            float sr = .10f, sg = .10f, sb = .10f, ns = 32f;
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] t = line.split("\\s+");
                if ("newmtl".equals(t[0]) && t.length >= 2) {
                    if (name != null) materials.put(name,
                            makeMaterial(r,g,b,alpha,ar,ag,ab,sr,sg,sb,ns));
                    name = t[1]; r = g = b = .5f; alpha = 1f;
                    ar = ag = ab = -1f; sr = sg = sb = .10f; ns = 32f;
                } else if ("Kd".equals(t[0]) && t.length >= 4) {
                    r = parseFloat(t[1]); g = parseFloat(t[2]); b = parseFloat(t[3]);
                } else if ("Ka".equals(t[0]) && t.length >= 4) {
                    ar = parseFloat(t[1]); ag = parseFloat(t[2]); ab = parseFloat(t[3]);
                } else if ("Ks".equals(t[0]) && t.length >= 4) {
                    sr = parseFloat(t[1]); sg = parseFloat(t[2]); sb = parseFloat(t[3]);
                } else if ("Ns".equals(t[0]) && t.length >= 2) {
                    ns = parseFloat(t[1]);
                } else if ("d".equals(t[0]) && t.length >= 2) {
                    alpha = clamp(parseFloat(t[1]), 0f, 1f);
                } else if ("Tr".equals(t[0]) && t.length >= 2) {
                    alpha = 1f - clamp(parseFloat(t[1]), 0f, 1f);
                }
            }
            if (name != null) materials.put(name,
                    makeMaterial(r,g,b,alpha,ar,ag,ab,sr,sg,sb,ns));
        }
    }

    private static Material makeMaterial(float r,float g,float b,float alpha,
                                         float ar,float ag,float ab,
                                         float sr,float sg,float sb,float ns) {
        return new Material(toColor(r,g,b,alpha),
                clamp(ar < 0f ? r*.24f : ar, 0f, 1f),
                clamp(ag < 0f ? g*.24f : ag, 0f, 1f),
                clamp(ab < 0f ? b*.24f : ab, 0f, 1f),
                clamp(sr,0f,1f),clamp(sg,0f,1f),clamp(sb,0f,1f),
                clamp(ns,2f,256f));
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
        final int uv;
        FaceIndex(int position, int normal, int uv) {
            this.position = position; this.normal = normal; this.uv = uv;
        }
    }

    private static FaceIndex parseFaceIndex(String token, int positionCount, int uvCount, int normalCount) {
        String[] fields = token.split("/", -1);
        int p = parseIndex(fields[0], positionCount);
        int n = -1;
        if (fields.length >= 3 && !fields[2].isEmpty()) n = parseIndex(fields[2], normalCount);
        int uv = -1;
        if (fields.length >= 2 && !fields[1].isEmpty()) uv = parseIndex(fields[1], uvCount);
        return new FaceIndex(p, n, uv);
    }

    private static int parseIndex(String value, int count) {
        int index = Integer.parseInt(value);
        if (index == 0) throw new IllegalArgumentException("OBJ index cannot be zero");
        int resolved = index > 0 ? index - 1 : count + index;
        if (resolved < 0 || resolved >= count)
            throw new IllegalArgumentException("OBJ index out of range: " + value);
        return resolved;
    }

    private static void addTriangle(Builder out, List<float[]> positions,
                                    List<float[]> normals, List<float[]> texcoords,
                                    FaceIndex ia, FaceIndex ib, FaceIndex ic) {
        float[] a = positions.get(ia.position);
        float[] b = positions.get(ib.position);
        float[] c = positions.get(ic.position);
        float[] faceNormal = faceNormal(a, b, c);
        float[] ua = ia.uv >= 0 ? texcoords.get(ia.uv) : projectUV(a, faceNormal);
        float[] ub = ib.uv >= 0 ? texcoords.get(ib.uv) : projectUV(b, faceNormal);
        float[] uc = ic.uv >= 0 ? texcoords.get(ic.uv) : projectUV(c, faceNormal);
        float[] tangent = tangent(a,b,c,ua,ub,uc,faceNormal);
        out.add(a, ia.normal >= 0 ? normals.get(ia.normal) : faceNormal, ua, tangent);
        out.add(b, ib.normal >= 0 ? normals.get(ib.normal) : faceNormal, ub, tangent);
        out.add(c, ic.normal >= 0 ? normals.get(ic.normal) : faceNormal, uc, tangent);
    }

    private static float[] projectUV(float[] p, float[] n) {
        float x=Math.abs(n[0]),y=Math.abs(n[1]),z=Math.abs(n[2]);
        if (x >= y && x >= z) return new float[]{p[2]*2.15f,p[1]*2.15f};
        if (y >= z) return new float[]{p[0]*2.15f,p[2]*2.15f};
        return new float[]{p[0]*2.15f,p[1]*2.15f};
    }

    private static float dot(float[] a,float[] b) {
        return a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
    }

    private static float[] cross(float[] a,float[] b) {
        return new float[]{a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]};
    }

    private static float[] tangent(float[] a,float[] b,float[] c,float[] ua,float[] ub,float[] uc,float[] n) {
        float du1=ub[0]-ua[0],dv1=ub[1]-ua[1],du2=uc[0]-ua[0],dv2=uc[1]-ua[1];
        float det=du1*dv2-du2*dv1;
        float[] t,bt;
        if (Math.abs(det)<0.00000001f) {
            t=normalize(cross(Math.abs(n[1])<.9f ? new float[]{0,1,0} : new float[]{1,0,0},n));
            return new float[]{t[0],t[1],t[2],1f};
        }
        float inv=1f/det;
        t=new float[3];bt=new float[3];
        for(int i=0;i<3;i++) {
            t[i]=((b[i]-a[i])*dv2-(c[i]-a[i])*dv1)*inv;
            bt[i]=((c[i]-a[i])*du1-(b[i]-a[i])*du2)*inv;
        }
        t=normalize(t);
        float sign=dot(cross(n,t),bt)<0 ? -1f : 1f;
        return new float[]{t[0],t[1],t[2],sign};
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
