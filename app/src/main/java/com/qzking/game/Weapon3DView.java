package com.qzking.game;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.view.MotionEvent;
import java.nio.*;
import java.util.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** QZKING procedural 3D weapon preview. Type: 0 sniper, 1 rifle, 2 pistol, 3 knife. */
public class Weapon3DView extends GLSurfaceView implements GLSurfaceView.Renderer {
    private volatile String name;
    private volatile int type, grade, style;
    private volatile float rx = 8f, ry = -18f;
    private volatile float zoom = 1f, fitScale = 1f, surfaceAspect = 1f;
    private volatile float recoil = 0f;
    private volatile boolean muzzleFlash = false;
    private volatile long inspectStartNs = 0L, fireStartNs = 0L;
    private volatile float inspectStartRx = 0f, inspectStartRy = 0f;
    private float lastX, lastY, lastDistance;
    private int program, ap, an, umvp, umodel, ucolor;
    private final float[] proj = new float[16], view = new float[16],
            vp = new float[16], rot = new float[16], local = new float[16],
            model = new float[16], mvp = new float[16];
    private Mesh cube, cylinder;
    private WeaponObjModel.Model m4a1Model;
    private ObjMaterialRenderer objRenderer;
    private boolean m4a1LoadAttempted;

    public Weapon3DView(Context c, String n, int t, int g, int s) {
        super(c);
        name = n == null ? "QZKING" : n;
        type = clamp(t, 0, 3); grade = clamp(g, 0, 6); style = s;
        setEGLContextClientVersion(2);
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setFocusable(true);
        requestRender();
    }

    public void setWeapon(String n, int t, int g, int s) {
        name = n == null ? "QZKING" : n;
        type = clamp(t, 0, 3);
        grade = clamp(g, 0, 6);
        style = s;
        inspectStartNs = 0L;
        fireStartNs = 0L;
        recoil = 0f;
        muzzleFlash = false;
        zoom = 1f;
        fitScale = computeFitScale(surfaceAspect);
        requestRender();
    }

    public void resetRotation() {
        rx = 8f;
        ry = -18f;
        zoom = 1f;
        recoil = 0f;
        muzzleFlash = false;
        inspectStartNs = 0L;
        fireStartNs = 0L;
        requestRender();
    }

    /** 播放武器360度检视动画。 */
    public void playInspectAnimation() {
        inspectStartRx = rx;
        inspectStartRy = ry;
        inspectStartNs = System.nanoTime();
        requestRender();
    }

    /** 播放展示用后坐和枪口闪光，不生成游戏子弹。 */
    public void fireOnce() {
        if (type == 3) return;
        fireStartNs = System.nanoTime();
        requestRender();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            lastX = e.getX();
            lastY = e.getY();
            lastDistance = 0f;
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            lastDistance = spacing(e);
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            if (e.getPointerCount() >= 2) {
                float distance = spacing(e);
                if (lastDistance > 0f && distance > 0f) {
                    zoom *= distance / lastDistance;
                    zoom = Math.max(0.65f, Math.min(1.60f, zoom));
                }
                lastDistance = distance;
            } else {
                ry += (e.getX() - lastX) * 0.55f;
                rx = Math.max(-65f, Math.min(65f,
                        rx + (e.getY() - lastY) * 0.40f));
                lastX = e.getX();
                lastY = e.getY();
            }
            requestRender();
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_UP) {
            int lifted = e.getActionIndex();
            if (e.getPointerCount() > 1) {
                int remaining = lifted == 0 ? 1 : 0;
                if (remaining < e.getPointerCount()) {
                    lastX = e.getX(remaining);
                    lastY = e.getY(remaining);
                }
            }
            lastDistance = 0f;
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            lastDistance = 0f;
            performClick();
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            lastDistance = 0f;
            return true;
        }
        return true;
    }

    private float spacing(MotionEvent e) {
        if (e.getPointerCount() < 2) return 0f;
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        GLES20.glClearColor(.075f, .105f, .155f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        cube = makeCube();
        cylinder = makeCylinder(20);
        program = makeProgram(VS, FS);
        ap = GLES20.glGetAttribLocation(program, "aPosition");
        an = GLES20.glGetAttribLocation(program, "aNormal");
        umvp = GLES20.glGetUniformLocation(program, "uMvp");
        umodel = GLES20.glGetUniformLocation(program, "uModel");
        ucolor = GLES20.glGetUniformLocation(program, "uColor");
        // Context recreated: load the rifle only if/when that family is shown.
        objRenderer = null;
        m4a1Model = null;
        m4a1LoadAttempted = false;
        Matrix.setLookAtM(view, 0, 0f, 1.15f, 5.2f, 0f, 0f, 0f, 0f, 1f, 0f);
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        GLES20.glViewport(0, 0, w, h);
        surfaceAspect = (float) w / (float) h;
        Matrix.perspectiveM(proj, 0, 42f, surfaceAspect, .1f, 100f);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        fitScale = computeFitScale(surfaceAspect);
    }

    /** 根据屏幕宽度和武器类别计算适配比例，避免竖屏裁切。 */
    private float computeFitScale(float aspect) {
        float safeAspect = Math.max(0.25f, aspect);
        float halfFovTan = (float) Math.tan(Math.toRadians(21.0));
        float visibleWidth = 2f * 5.2f * halfFovTan * safeAspect * 0.82f;
        String n = name == null ? "" : name.toUpperCase(Locale.ROOT);
        float modelWidth;
        if (isShotgunName(n)) modelWidth = 3.1f;
        else if (type == 0) modelWidth = 4.3f;
        else if (type == 2) modelWidth = 1.7f;
        else if (type == 3) modelWidth = 2.5f;
        else modelWidth = rifleFamily() == 0 ? 4.1f : 3.9f;
        return Math.max(0.22f, Math.min(1f, visibleWidth / modelWidth));
    }

    @Override public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (program == 0 || cube == null || cylinder == null) return;

        updateAnimations(System.nanoTime());
        GLES20.glUseProgram(program);
        Matrix.setIdentityM(rot, 0);
        Matrix.rotateM(rot, 0, ry, 0, 1, 0);
        Matrix.rotateM(rot, 0, rx, 1, 0, 0);
        Matrix.translateM(rot, 0, 0.20f + recoil, 0f, 0f);
        float scale = fitScale * zoom;
        Matrix.scaleM(rot, 0, scale, scale, scale);

        drawWeapon();
        if (muzzleFlash) drawMuzzleFlash();
        if (inspectStartNs != 0L || fireStartNs != 0L) requestRender();
    }

    private void updateAnimations(long now) {
        long start = inspectStartNs;
        if (start != 0L) {
            float t = (now - start) / 1_350_000_000f;
            if (t >= 1f) {
                ry = inspectStartRy + 360f;
                rx = inspectStartRx;
                inspectStartNs = 0L;
            } else {
                float eased = t * t * (3f - 2f * t);
                ry = inspectStartRy + 360f * eased;
                rx = inspectStartRx + (float) Math.sin(Math.PI * t) * 16f;
            }
        }

        start = fireStartNs;
        if (start != 0L) {
            float t = (now - start) / 230_000_000f;
            if (t >= 1f) {
                recoil = 0f;
                muzzleFlash = false;
                fireStartNs = 0L;
            } else {
                recoil = 0.12f * (float) Math.sin(Math.PI * t);
                muzzleFlash = t < 0.18f;
            }
        }
    }

    private void drawWeapon() {
        String n = name == null ? "" : name.toUpperCase(Locale.ROOT);
        if (isShotgunName(n)) {
            shotgun();
            return;
        }
        if (type == 1 && rifleFamily() == 0) {
            ensureM4A1Loaded();
            if (m4a1Model != null) {
                drawM4A1ObjPreview();
                return;
            }
        }
        if (type == 0) sniper();
        else if (type == 2) pistol();
        else if (type == 3) knife();
        else rifle();
    }

    private void ensureM4A1Loaded() {
        if (m4a1LoadAttempted) return;
        m4a1LoadAttempted = true;
        try {
            m4a1Model = WeaponObjModel.load(getContext(), "weapons/rifle/m4a1.obj");
            objRenderer = ObjMaterialRenderer.tryCreate(getContext());
            android.util.Log.i("QZKING", "V5.5 Weapon preview: "
                    + (objRenderer != null ? "OBJ+TEX " : "OBJ BASIC ")
                    + m4a1Model.triangleCount() + " tris");
        } catch (Exception e) {
            m4a1Model = null;
            android.util.Log.e("QZKING", "Weapon preview M4A1 OBJ load failed", e);
        }
    }

    private boolean isShotgunName(String n) {
        return n.contains("气锤") || n.contains("SHOTGUN")
                || n.contains("霰弹") || n.contains("散弹");
    }

    /** 与 GameView 使用相同的 AR 家族映射：AR-01 为 M4A1。 */
    private int rifleFamily() {
        String n = name == null ? "" : name.toUpperCase(Locale.ROOT);
        if (n.contains("AK") || n.contains("47")) return 1;
        if (n.contains("G36")) return 2;
        if (n.contains("QBZ") || n.contains("95")) return 3;
        if (n.contains("RPK")) return 4;
        return Math.floorMod(Math.floorMod(style, 5) - 1, 5);
    }

    /** 在仓库详情页绘制真实 M4A1 OBJ 多部件模型。 */
    private void drawM4A1ObjPreview() {
        if (m4a1Model == null) return;
        Matrix.setIdentityM(local, 0);
        Matrix.translateM(local, 0, 0.14f, 0.18f, 0f);
        Matrix.scaleM(local, 0, 0.94f, 0.94f, 0.94f);
        Matrix.multiplyMM(model, 0, rot, 0, local, 0);

        boolean advanced = objRenderer != null;
        if (advanced) objRenderer.begin(0f, 1.15f, 5.2f);
        try {
            for (WeaponObjModel.Part part : m4a1Model.parts) {
                int color = part.color;
                String material = part.materialName == null ? "" : part.materialName.toLowerCase(Locale.ROOT);
                if (material.contains("polymer") || material.contains("rubber")) {
                    color = blend(color, base(), 0.12f);
                } else if (material.contains("accent")) {
                    color = accent();
                }
                if (advanced) objRenderer.draw(part, model, vp, color);
                else drawObjBuffer(part.vertices, part.vertexCount, color);
            }
        } finally {
            if (advanced) objRenderer.end(program);
        }
    }

    private void drawObjBuffer(FloatBuffer data, int count, int color) {
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        GLES20.glUniformMatrix4fv(umvp, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(umodel, 1, false, model, 0);
        GLES20.glUniform4f(ucolor, red(color), green(color), blue(color), 1f);
        FloatBuffer positions = data.duplicate();
        positions.position(0);
        FloatBuffer normals = data.duplicate();
        normals.position(3);
        GLES20.glEnableVertexAttribArray(ap);
        GLES20.glEnableVertexAttribArray(an);
        GLES20.glVertexAttribPointer(ap, 3, GLES20.GL_FLOAT, false, 24, positions);
        GLES20.glVertexAttribPointer(an, 3, GLES20.GL_FLOAT, false, 24, normals);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
        GLES20.glDisableVertexAttribArray(ap);
        GLES20.glDisableVertexAttribArray(an);
    }

    private void rifle() {
        String n = name == null ? "" : name.toUpperCase(Locale.ROOT);
        boolean ak=n.contains("AK"), g36=n.contains("G36"), qbz=n.contains("QBZ"), rpk=n.contains("RPK");
        int b=base(), d=0xFF171D26, a=accent(), wood=0xFF765039;
        box(.94f,.03f,0,.68f,.19f,.27f,ak?wood:b,0);
        box(1.27f,.03f,0,.12f,.23f,.30f,d,0);
        box(.05f,.05f,0,.88f,.29f,.36f,b,0);
        box(-.02f,.205f,0,.78f,.09f,.34f,blend(b,0xFFB7C0CC,.2f),0);
        box(-.58f,.075f,0,.68f,.235f,.34f,ak?wood:blend(b,d,.25f),0);
        barrel(-1.18f,.105f,0,rpk?1.38f:1.12f,.045f,d);
        barrel(-1.78f,.105f,0,.16f,.068f,0xFF10151D);
        for(int i=0;i<5;i++) box(-.82f+i*.105f,.08f,.178f,.035f,.14f,.012f,d,0);
        box(ak||rpk?-.02f:(qbz?.52f:-.10f),-.30f,0,.23f,ak||rpk?.50f:.46f,.22f,d,ak||rpk?-12f:0);
        box(.36f,-.235f,0,.19f,.38f,.22f,blend(b,d,.42f),12f);
        box(.16f,-.13f,0,.22f,.035f,.16f,d,0);
        box(-.02f,.285f,0,.94f,.045f,.16f,d,0);
        for(int i=0;i<8;i++) box(-.43f+i*.115f,.315f,0,.045f,.025f,.18f,a,0);
        if(g36) {
            box(-.12f,.43f,0,.64f,.18f,.16f,d,0);
            box(-.12f,.53f,0,.44f,.035f,.12f,a,0);
        } else {
            box(-.54f,.39f,0,.10f,.18f,.12f,d,0);
            box(.36f,.39f,0,.10f,.16f,.12f,d,0);
        }
        // Additional top rail and side receiver details.
        box(-.05f,.365f,0,.96f,.035f,.13f,d,0);
        for(int i=0;i<9;i++) {
            box(-.43f+i*.105f,.39f,0,.035f,.035f,.15f,a,0);
        }
        box(.12f,.16f,.185f,.30f,.055f,.025f,d,0);
        box(-.45f,.16f,.185f,.22f,.045f,.025f,0xFF10151D,0);
        box(.36f,-.30f,.125f,.12f,.20f,.025f,0xFF10151D,0);
        box(.05f,.05f,.208f,.18f,.035f,.018f,a,0);
    }

    private void sniper() {
        int b=base(),d=0xFF151B24,a=accent();
        box(.88f,.015f,0,.76f,.24f,.30f,b,0);
        box(1.24f,.015f,0,.16f,.29f,.34f,d,0);
        box(.02f,.08f,0,.96f,.27f,.35f,b,0);
        box(-.60f,.08f,0,.62f,.20f,.29f,blend(b,d,.25f),0);
        barrel(-1.30f,.12f,0,1.55f,.042f,d);
        barrel(-2.05f,.12f,0,.16f,.065f,0xFF10151D);
        box(-.02f,.29f,0,.44f,.10f,.18f,d,0);
        barrel(-.05f,.46f,0,.62f,.105f,0xFF252E3B);
        barrel(-.37f,.46f,0,.08f,.135f,a);
        barrel(.27f,.46f,0,.08f,.135f,a);
        box(.03f,-.22f,0,.20f,.40f,.20f,d,0);
        box(.36f,-.20f,0,.17f,.34f,.20f,b,10);
        box(-.92f,-.27f,.13f,.055f,.56f,.055f,d,-18);
        box(-.92f,-.27f,-.13f,.055f,.56f,.055f,d,-18);

        // Scope adjustment turret and bolt detail.
        box(-.05f,.58f,0,.18f,.13f,.18f,d,0);
        box(-.05f,.655f,0,.11f,.025f,.12f,a,0);
        barrel(.42f,.29f,.18f,.14f,.025f,d);
        box(.42f,.37f,.18f,.07f,.14f,.07f,a,0);
    }

    private void pistol() {
        int b=base(),d=0xFF151B24,a=accent();
        box(-.02f,.10f,0,.95f,.27f,.32f,b,0);
        box(-.02f,.235f,0,.82f,.045f,.28f,blend(b,0xFFB7C0CC,.22f),0);
        barrel(-.53f,.11f,0,.46f,.045f,d);
        barrel(-.78f,.11f,0,.09f,.065f,0xFF10151D);
        box(.23f,-.22f,0,.30f,.52f,.25f,blend(b,d,.42f),12);
        box(.23f,-.43f,0,.20f,.08f,.20f,d,12);
        box(.03f,-.08f,0,.25f,.035f,.17f,d,0);
        box(-.38f,.29f,0,.08f,.10f,.08f,d,0);
        box(.35f,.29f,0,.08f,.10f,.08f,d,0);
        box(-.02f,.105f,.17f,.30f,.035f,.018f,a,0);

        // Trigger guard, trigger and slide side detail.
        box(.06f,-.12f,0,.34f,.045f,.20f,d,0);
        box(.10f,-.17f,0,.08f,.11f,.07f,a,0);
        box(-.12f,.17f,.17f,.35f,.035f,.025f,d,0);
    }

    private void knife() {
        int b=base(),d=0xFF171D26,a=accent();
        box(.78f,0,0,.82f,.18f,.22f,d,0);
        for(int i=0;i<5;i++) box(.48f+i*.13f,0,.12f,.025f,.20f,.018f,a,0);
        box(.30f,0,0,.12f,.34f,.30f,a,0);
        box(-.38f,0,0,1.30f,.12f,.25f,b,0);
        box(-1.02f,0,0,.20f,.07f,.19f,blend(b,0xFFFFFFFF,.42f),0);
        box(-.38f,-.068f,0,1.25f,.018f,.26f,0xFFE4EDF5,0);
    }

    private void shotgun() {
        int b=base(),d=0xFF171D26,a=accent();
        box(.83f,0,0,.60f,.23f,.30f,d,0);
        box(.10f,.08f,0,.75f,.34f,.40f,b,0);
        // Twin barrel layout.
        for(float z : new float[]{-.075f,.075f}) {
            barrel(-.78f,.13f,z,1.05f,.055f,d);
            barrel(-1.34f,.13f,z,.16f,.07f,a);
        }
        box(.18f,-.23f,0,.24f,.42f,.23f,d,12);
        box(-.48f,-.13f,0,.22f,.22f,.25f,blend(b,d,.25f),0);
        box(-.02f,.30f,0,.60f,.06f,.17f,d,0);
        box(-.02f,.36f,0,.38f,.035f,.12f,a,0);
    }

    private void drawMuzzleFlash() {
        if(type==3) return;
        String n=name==null?"":name.toUpperCase(Locale.ROOT);
        float x;
        if(isShotgunName(n)) x=-1.45f;
        else if(type==2) x=-.86f;
        else if(type==0) x=-2.15f;
        else x=-1.92f;
        box(x-.06f,.12f,0,.22f,.14f,.14f,0xFFFF8A22,0);
        box(x-.20f,.12f,0,.16f,.07f,.07f,0xFFFFF3A0,0);
    }

    private void box(float x,float y,float z,float sx,float sy,float sz,int color,float rz) {
        draw(cube,x,y,z,sx,sy,sz,rz,color);
    }

    private void barrel(float x,float y,float z,float len,float radius,int color) {
        draw(cylinder,x,y,z,len,radius*2,radius*2,0,color);
    }

    private void draw(Mesh mesh,float x,float y,float z,float sx,float sy,float sz,float rz,int color) {
        if(mesh==null) return;
        Matrix.setIdentityM(local,0);
        Matrix.translateM(local,0,x,y,z);
        if(rz!=0) Matrix.rotateM(local,0,rz,0,0,1);
        Matrix.scaleM(local,0,sx,sy,sz);
        Matrix.multiplyMM(model,0,rot,0,local,0);
        Matrix.multiplyMM(mvp,0,vp,0,model,0);
        GLES20.glUniformMatrix4fv(umvp,1,false,mvp,0);
        GLES20.glUniformMatrix4fv(umodel,1,false,model,0);
        GLES20.glUniform4f(ucolor,red(color),green(color),blue(color),1f);
        FloatBuffer p=mesh.data.duplicate(); p.position(0);
        FloatBuffer n=mesh.data.duplicate(); n.position(3);
        GLES20.glEnableVertexAttribArray(ap);
        GLES20.glEnableVertexAttribArray(an);
        GLES20.glVertexAttribPointer(ap,3,GLES20.GL_FLOAT,false,24,p);
        GLES20.glVertexAttribPointer(an,3,GLES20.GL_FLOAT,false,24,n);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,mesh.count);
        GLES20.glDisableVertexAttribArray(ap);
        GLES20.glDisableVertexAttribArray(an);
    }

    private static Mesh makeCube() {
        ArrayList<Float> v=new ArrayList<>();
        face(v,new float[]{-.5f,-.5f,.5f},new float[]{.5f,-.5f,.5f},new float[]{.5f,.5f,.5f},new float[]{-.5f,.5f,.5f},0,0,1);
        face(v,new float[]{.5f,-.5f,-.5f},new float[]{-.5f,-.5f,-.5f},new float[]{-.5f,.5f,-.5f},new float[]{.5f,.5f,-.5f},0,0,-1);
        face(v,new float[]{.5f,-.5f,.5f},new float[]{.5f,-.5f,-.5f},new float[]{.5f,.5f,-.5f},new float[]{.5f,.5f,.5f},1,0,0);
        face(v,new float[]{-.5f,-.5f,-.5f},new float[]{-.5f,-.5f,.5f},new float[]{-.5f,.5f,.5f},new float[]{-.5f,.5f,-.5f},-1,0,0);
        face(v,new float[]{-.5f,.5f,.5f},new float[]{.5f,.5f,.5f},new float[]{.5f,.5f,-.5f},new float[]{-.5f,.5f,-.5f},0,1,0);
        face(v,new float[]{-.5f,-.5f,-.5f},new float[]{.5f,-.5f,-.5f},new float[]{.5f,-.5f,.5f},new float[]{-.5f,-.5f,.5f},0,-1,0);
        return new Mesh(buffer(v),v.size()/6);
    }

    private static Mesh makeCylinder(int seg) {
        ArrayList<Float> v=new ArrayList<>();
        for(int i=0;i<seg;i++) {
            double a0=2*Math.PI*i/seg,a1=2*Math.PI*(i+1)/seg;
            float y0=(float)Math.cos(a0)*.5f,z0=(float)Math.sin(a0)*.5f;
            float y1=(float)Math.cos(a1)*.5f,z1=(float)Math.sin(a1)*.5f;
            float[] p1={-.5f,y0,z0},p2={.5f,y0,z0},p3={.5f,y1,z1},p4={-.5f,y1,z1};
            float[] n0={0,(float)Math.cos(a0),(float)Math.sin(a0)};
            float[] n1={0,(float)Math.cos(a1),(float)Math.sin(a1)};
            vertex(v,p1,n0);vertex(v,p2,n0);vertex(v,p3,n1);
            vertex(v,p1,n0);vertex(v,p3,n1);vertex(v,p4,n1);
            float[] lc={-.5f,0,0},ln={-1,0,0},rc={.5f,0,0},rn={1,0,0};
            vertex(v,lc,ln);vertex(v,p4,ln);vertex(v,p1,ln);
            vertex(v,rc,rn);vertex(v,p2,rn);vertex(v,p3,rn);
        }
        return new Mesh(buffer(v),v.size()/6);
    }

    private static void face(ArrayList<Float> v,float[] a,float[] b,float[] c,float[] d,float x,float y,float z) {
        float[] n={x,y,z};
        vertex(v,a,n);vertex(v,b,n);vertex(v,c,n);
        vertex(v,a,n);vertex(v,c,n);vertex(v,d,n);
    }

    private static void vertex(ArrayList<Float> v,float[] p,float[] n) {
        for(float f:p) v.add(f);
        for(float f:n) v.add(f);
    }

    private static FloatBuffer buffer(ArrayList<Float> v) {
        ByteBuffer bb=ByteBuffer.allocateDirect(v.size()*4).order(ByteOrder.nativeOrder());
        FloatBuffer fb=bb.asFloatBuffer();
        for(Float f:v) fb.put(f);
        fb.position(0);
        return fb;
    }

    private static class Mesh {
        final FloatBuffer data; final int count;
        Mesh(FloatBuffer d,int c){data=d;count=c;}
    }

    private int base() {
        String n=name==null?"":name;
        if(n.contains("黄金")||n.toUpperCase(Locale.ROOT).contains("GOLD")) return 0xFFFFC928;
        if(n.contains("北冰洋")||n.contains("冰")||n.contains("极寒")) return 0xFF83CFF5;
        if(n.contains("碧焰")||n.contains("蓝焰")) return 0xFF287FCB;
        if(n.contains("烈焰")||n.contains("赤焰")) return 0xFFC94A35;
        if(n.toUpperCase(Locale.ROOT).contains("AK")) return 0xFF725039;
        return new int[]{0xFF343A43,0xFF606C79,0xFF775D43,0xFF343E35,0xFF704B4B,0xFF303B58,0xFF6D6D79,0xFF7D6639,0xFF393939,0xFF515C69}[Math.floorMod(style,10)];
    }

    private int accent() {
        if(name!=null&&(name.contains("黄金")||name.toUpperCase(Locale.ROOT).contains("GOLD"))) return 0xFFFFE28A;
        if(name!=null&&(name.contains("北冰洋")||name.contains("冰"))) return 0xFFBCEEFF;
        return new int[]{0xFF909090,0xFFE0E0E0,0xFF42E66C,0xFF389BFF,0xFFBC65FF,0xFFFFC342,0xFFFF4040}[clamp(grade,0,6)];
    }

    private static int blend(int a,int b,float t) {
        t=Math.max(0,Math.min(1,t));
        int r=(int)(((a>>16)&255)+(((b>>16)&255)-((a>>16)&255))*t);
        int g=(int)(((a>>8)&255)+(((b>>8)&255)-((a>>8)&255))*t);
        int bl=(int)((a&255)+((b&255)-(a&255))*t);
        return 0xFF000000|(r<<16)|(g<<8)|bl;
    }

    private static float red(int c){return ((c>>16)&255)/255f;}
    private static float green(int c){return ((c>>8)&255)/255f;}
    private static float blue(int c){return (c&255)/255f;}
    private static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}

    private static final String VS =
            "attribute vec3 aPosition; attribute vec3 aNormal;" +
            "uniform mat4 uMvp; uniform mat4 uModel; varying vec3 vNormal;" +
            "void main(){gl_Position=uMvp*vec4(aPosition,1.0);" +
            "vNormal=normalize((uModel*vec4(aNormal,0.0)).xyz);}";

    private static final String FS =
            "precision mediump float; uniform vec4 uColor; varying vec3 vNormal;" +
            "void main(){vec3 n=normalize(vNormal);" +
            "vec3 l=normalize(vec3(-0.45,0.85,0.55));" +
            "float d=max(dot(n,l),0.0); float light=0.38+0.62*d;" +
            "gl_FragColor=vec4(uColor.rgb*light,uColor.a);}";

    private static int makeProgram(String vs,String fs) {
        int v=shader(GLES20.GL_VERTEX_SHADER,vs),f=shader(GLES20.GL_FRAGMENT_SHADER,fs);
        int p=GLES20.glCreateProgram();
        GLES20.glAttachShader(p,v); GLES20.glAttachShader(p,f); GLES20.glLinkProgram(p);
        int[] ok=new int[1]; GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0);
        if(ok[0]==0) {
            String error=GLES20.glGetProgramInfoLog(p);
            GLES20.glDeleteProgram(p);
            throw new RuntimeException("Weapon3DView program link error: "+error);
        }
        GLES20.glDeleteShader(v); GLES20.glDeleteShader(f);
        return p;
    }

    private static int shader(int type,String source) {
        int s=GLES20.glCreateShader(type);
        GLES20.glShaderSource(s,source); GLES20.glCompileShader(s);
        int[] ok=new int[1]; GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0) {
            String error=GLES20.glGetShaderInfoLog(s);
            GLES20.glDeleteShader(s);
            throw new RuntimeException("Weapon3DView shader compile error: "+error);
        }
        return s;
    }
}
