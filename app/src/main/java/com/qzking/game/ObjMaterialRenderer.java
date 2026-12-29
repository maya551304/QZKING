package com.qzking.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.IdentityHashMap;
import java.util.Locale;

/** V5.6 opaque game-asset pass: UV material/normal maps, mipmaps, static VBOs. */
final class ObjMaterialRenderer {
    private static final String VERTEX =
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aNormal;\n" +
            "attribute vec2 aUV;\n" +
            "attribute vec4 aTangent;\n" +
            "uniform mat4 uMvp;\n" +
            "uniform mat4 uModel;\n" +
            "varying mediump vec3 vNormal;\n" +
            "varying mediump vec3 vPosition;\n" +
            "varying mediump vec2 vUV;\n" +
            "varying mediump vec4 vTangent;\n" +
            "void main(){\n" +
            " vPosition=(uModel*vec4(aPosition,1.0)).xyz;\n" +
            " vec3 scale2=vec3(dot(uModel[0].xyz,uModel[0].xyz),dot(uModel[1].xyz,uModel[1].xyz),dot(uModel[2].xyz,uModel[2].xyz));\n" +
            " vNormal=(uModel*vec4(aNormal/max(scale2,vec3(0.00001)),0.0)).xyz;\n" +
            " vTangent=vec4((uModel*vec4(aTangent.xyz,0.0)).xyz,aTangent.w);\n" +
            " vUV=aUV;\n" +
            " gl_Position=uMvp*vec4(aPosition,1.0);\n" +
            "}\n";
    // Roughness-controlled Blinn/Schlick approximation; no IBL or shadow map.
    private static final String FRAGMENT =
            "precision mediump float;\n" +
            "uniform vec3 uEye;\n" +
            "uniform vec3 uDiffuse;\n" +
            "uniform vec3 uAmbient;\n" +
            "uniform vec3 uSpecular;\n" +
            "uniform float uShininess;\n" +
            "uniform float uMetal;\n" +
            "uniform sampler2D uSurface;\n" +
            "uniform sampler2D uNormalMap;\n" +
            "varying mediump vec3 vNormal;\n" +
            "varying mediump vec3 vPosition;\n" +
            "varying mediump vec2 vUV;\n" +
            "varying mediump vec4 vTangent;\n" +
            "void main(){\n" +
            " vec3 n0=normalize(vNormal);\n" +
            " vec3 t0=vTangent.xyz-n0*dot(n0,vTangent.xyz);\n" +
            " if(dot(t0,t0)<0.00001) t0=cross(abs(n0.y)<0.95?vec3(0.0,1.0,0.0):vec3(1.0,0.0,0.0),n0);\n" +
            " vec3 t=normalize(t0);\n" +
            " vec3 b=normalize(cross(n0,t))*vTangent.w;\n" +
            " vec3 tex=texture2D(uSurface,vUV).rgb;\n" +
            " vec3 bump=texture2D(uNormalMap,vUV).xyz*2.0-1.0;\n" +
            " vec3 n=normalize(t*bump.x*0.72+b*bump.y*0.72+n0*max(0.1,bump.z));\n" +
            " vec3 v=normalize(uEye-vPosition);\n" +
            " vec3 key=normalize(vec3(-0.48,0.80,0.46));\n" +
            " vec3 fill=normalize(vec3(0.72,0.25,0.64));\n" +
            " float ndk=max(dot(n,key),0.0);\n" +
            " float ndf=max(dot(n,fill),0.0);\n" +
            " float sky=clamp(n.y*0.5+0.5,0.0,1.0);\n" +
            " float rough=clamp(tex.g,0.12,0.95);\n" +
            " float gloss=mix(uShininess,8.0,rough*rough);\n" +
            " float edge=pow(1.0-clamp(dot(n,v),0.0,1.0),4.0);\n" +
            " float s1=pow(max(dot(n,normalize(key+v)),0.0),gloss)*ndk;\n" +
            " float s2=pow(max(dot(n,normalize(fill+v)),0.0),max(4.0,gloss*0.60))*ndf;\n" +
            " vec3 base=uDiffuse*(0.60+0.46*tex.r)*(1.0+uMetal*tex.b*0.30);\n" +
            " vec3 diffuse=base*(0.23+0.17*sky+0.57*ndk+0.21*ndf);\n" +
            " vec3 reflectance=uSpecular*(1.0-rough*0.45);\n" +
            " vec3 light=diffuse+uAmbient*0.48+reflectance*(0.52*s1+0.26*s2+(0.025+0.055*uMetal)*edge);\n" +
            " gl_FragColor=vec4(pow(clamp(light,0.0,1.0),vec3(0.75)),1.0);\n" +
            "}\n";

    private final int program, ap, an, auv, atan, umvp, umodel, ueye, udiffuse, uambient,
            uspecular, ushine, umet, usurface, unormal;
    private final int[] textures = new int[8];
    private final float[] mvp = new float[16];
    private final IdentityHashMap<WeaponObjModel.Part,Integer> buffers = new IdentityHashMap<>();
    private int boundKind=-1;

    static ObjMaterialRenderer tryCreate(Context context) {
        try {
            return new ObjMaterialRenderer(context);
        } catch (Exception e) {
            Log.e("QZKING", "V5.6 texture shader unavailable; use basic OBJ render", e);
            return null;
        }
    }

    private ObjMaterialRenderer(Context context) throws IOException {
        int v=0,f=0,p=0;
        boolean success=false;
        try {
            v=compile(GLES20.GL_VERTEX_SHADER,VERTEX);
            f=compile(GLES20.GL_FRAGMENT_SHADER,FRAGMENT);
            p=GLES20.glCreateProgram();
            if(p==0) throw new IllegalStateException("glCreateProgram failed");
            GLES20.glAttachShader(p,v); GLES20.glAttachShader(p,f); GLES20.glLinkProgram(p);
            int[] ok=new int[1]; GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0);
            if(ok[0]==0) throw new IllegalStateException(GLES20.glGetProgramInfoLog(p));
            program=p;
            ap=require(GLES20.glGetAttribLocation(p,"aPosition"),"aPosition");
            an=require(GLES20.glGetAttribLocation(p,"aNormal"),"aNormal");
            auv=require(GLES20.glGetAttribLocation(p,"aUV"),"aUV");
            atan=require(GLES20.glGetAttribLocation(p,"aTangent"),"aTangent");
            umvp=require(GLES20.glGetUniformLocation(p,"uMvp"),"uMvp");
            umodel=require(GLES20.glGetUniformLocation(p,"uModel"),"uModel");
            ueye=require(GLES20.glGetUniformLocation(p,"uEye"),"uEye");
            udiffuse=require(GLES20.glGetUniformLocation(p,"uDiffuse"),"uDiffuse");
            uambient=require(GLES20.glGetUniformLocation(p,"uAmbient"),"uAmbient");
            uspecular=require(GLES20.glGetUniformLocation(p,"uSpecular"),"uSpecular");
            ushine=require(GLES20.glGetUniformLocation(p,"uShininess"),"uShininess");
            umet=require(GLES20.glGetUniformLocation(p,"uMetal"),"uMetal");
            usurface=require(GLES20.glGetUniformLocation(p,"uSurface"),"uSurface");
            unormal=require(GLES20.glGetUniformLocation(p,"uNormalMap"),"uNormalMap");
            GLES20.glGenTextures(textures.length,textures,0);
            String[] names={"metal","polymer","rubber","cloth"};
            for(int i=0;i<names.length;i++) {
                uploadTexture(context,textures[2*i],names[i]+"_surface.png");
                uploadTexture(context,textures[2*i+1],names[i]+"_normal.png");
            }
            success=true;
        } finally {
            if(v!=0) GLES20.glDeleteShader(v);
            if(f!=0) GLES20.glDeleteShader(f);
            if(!success) {
                if(p!=0) GLES20.glDeleteProgram(p);
                GLES20.glDeleteTextures(textures.length,textures,0);
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,0);
        }
    }

    private static void uploadTexture(Context context,int id,String name) throws IOException {
        if(id==0)throw new IOException("texture allocation failed: "+name);
        Bitmap image;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inScaled=false;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=context.getAssets().open((name.startsWith("cloth_")?"viewmodel/":"weapons/rifle/surfaces/")+name)) {
            image=BitmapFactory.decodeStream(in,null,options);
        }
        if(image==null) throw new IOException("Cannot decode "+name);
        try {
            if(image.getWidth()!=512 || image.getHeight()!=512) throw new IOException("Bad texture size "+name);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,id);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR_MIPMAP_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_REPEAT);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_REPEAT);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,image,0);
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            int err=GLES20.glGetError();
            if(err!=GLES20.GL_NO_ERROR) throw new IOException("GL texture error "+err+": "+name);
        } finally { image.recycle(); }
    }

    private static int require(int i,String n) {
        if(i<0)throw new IllegalStateException("Missing shader location: "+n);
        return i;
    }

    private static int compile(int type,String source) {
        int sh=GLES20.glCreateShader(type);
        if(sh==0)throw new IllegalStateException("glCreateShader failed");
        GLES20.glShaderSource(sh,source);GLES20.glCompileShader(sh);
        int[] ok=new int[1];GLES20.glGetShaderiv(sh,GLES20.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0){String e=GLES20.glGetShaderInfoLog(sh);GLES20.glDeleteShader(sh);throw new IllegalStateException(e);}
        return sh;
    }

    void begin(float x,float y,float z) {
        GLES20.glUseProgram(program); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
        GLES20.glUniform3f(ueye,x,y,z);
        GLES20.glUniform1i(usurface,0);GLES20.glUniform1i(unormal,1);
        GLES20.glEnableVertexAttribArray(ap);GLES20.glEnableVertexAttribArray(an);
        GLES20.glEnableVertexAttribArray(auv);GLES20.glEnableVertexAttribArray(atan);
        boundKind=-1;
    }

    private void bindMaterial(String material) {
        String n=material==null?"":material.toLowerCase(Locale.ROOT);
        int kind=n.contains("cloth")?3:(n.contains("rubber")?2:(n.contains("polymer")?1:0));
        if(kind!=boundKind) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,textures[kind*2]);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,textures[kind*2+1]);
            boundKind=kind;
        }
        float metal=kind==0 && !n.contains("slot_dark") && !n.contains("glass") && !n.contains("accent") ? .75f:0f;
        GLES20.glUniform1f(umet,metal);
    }

    private int getBuffer(WeaponObjModel.Part part) {
        Integer cached=buffers.get(part);
        if(cached!=null)return cached;
        FloatBuffer joined=ByteBuffer.allocateDirect(part.vertexCount*48)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        FloatBuffer a=part.vertices.duplicate(), b=part.surface.duplicate();
        a.position(0);b.position(0);
        for(int i=0;i<part.vertexCount;i++){
            for(int j=0;j<6;j++)joined.put(a.get());
            for(int j=0;j<6;j++)joined.put(b.get());
        }
        joined.position(0);
        int[] id=new int[1];GLES20.glGenBuffers(1,id,0);
        if(id[0]!=0){
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,id[0]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER,part.vertexCount*48,joined,GLES20.GL_STATIC_DRAW);
            if(GLES20.glGetError()!=GLES20.GL_NO_ERROR){
                GLES20.glDeleteBuffers(1,id,0);id[0]=0;
            }
        }
        buffers.put(part,id[0]);return id[0];
    }

    void draw(WeaponObjModel.Part part,float[] model,float[] vp,int color) {
        Matrix.multiplyMM(mvp,0,vp,0,model,0);
        GLES20.glUniformMatrix4fv(umvp,1,false,mvp,0);
        GLES20.glUniformMatrix4fv(umodel,1,false,model,0);
        WeaponObjModel.Material m=part.material;
        GLES20.glUniform3f(udiffuse,Color.red(color)/255f,Color.green(color)/255f,Color.blue(color)/255f);
        GLES20.glUniform3f(uambient,m.ar,m.ag,m.ab);
        GLES20.glUniform3f(uspecular,m.sr,m.sg,m.sb);
        GLES20.glUniform1f(ushine,m.shininess);
        bindMaterial(part.materialName);
        int id=getBuffer(part);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,id);
        if(id!=0) {
            GLES20.glVertexAttribPointer(ap,3,GLES20.GL_FLOAT,false,48,0);
            GLES20.glVertexAttribPointer(an,3,GLES20.GL_FLOAT,false,48,12);
            GLES20.glVertexAttribPointer(auv,2,GLES20.GL_FLOAT,false,48,24);
            GLES20.glVertexAttribPointer(atan,4,GLES20.GL_FLOAT,false,48,32);
        } else {
            FloatBuffer a=part.vertices.duplicate(),b=part.vertices.duplicate(),
                    u=part.surface.duplicate(),t=part.surface.duplicate();
            a.position(0);b.position(3);u.position(0);t.position(2);
            GLES20.glVertexAttribPointer(ap,3,GLES20.GL_FLOAT,false,24,a);
            GLES20.glVertexAttribPointer(an,3,GLES20.GL_FLOAT,false,24,b);
            GLES20.glVertexAttribPointer(auv,2,GLES20.GL_FLOAT,false,24,u);
            GLES20.glVertexAttribPointer(atan,4,GLES20.GL_FLOAT,false,24,t);
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,part.vertexCount);
    }

    void end(int restoreProgram) {
        GLES20.glDisableVertexAttribArray(ap);GLES20.glDisableVertexAttribArray(an);
        GLES20.glDisableVertexAttribArray(auv);GLES20.glDisableVertexAttribArray(atan);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,0);
        GLES20.glUseProgram(restoreProgram);
    }
}
