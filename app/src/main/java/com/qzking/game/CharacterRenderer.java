package com.qzking.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** V5.8 GPU joint rendering: 14 transforms, one rigid bone per vertex, seven material VBOs. */
final class CharacterRenderer {
    private static final String VERTEX =
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aNormal;\n" +
            "attribute vec2 aUV;\n" +
            "attribute float aBone;\n" +
            "uniform mat4 uVp;\n" +
            "uniform mat4 uBones[14];\n" +
            "varying mediump vec3 vN;\n" +
            "varying mediump vec3 vP;\n" +
            "varying mediump vec2 vUV;\n" +
            "mat4 bone(float i){\n" +
            " if(i<0.5)return uBones[0];\n" +
            " if(i<1.5)return uBones[1];\n" +
            " if(i<2.5)return uBones[2];\n" +
            " if(i<3.5)return uBones[3];\n" +
            " if(i<4.5)return uBones[4];\n" +
            " if(i<5.5)return uBones[5];\n" +
            " if(i<6.5)return uBones[6];\n" +
            " if(i<7.5)return uBones[7];\n" +
            " if(i<8.5)return uBones[8];\n" +
            " if(i<9.5)return uBones[9];\n" +
            " if(i<10.5)return uBones[10];\n" +
            " if(i<11.5)return uBones[11];\n" +
            " if(i<12.5)return uBones[12];\n" +
            " return uBones[13];\n" +
            "}\n" +
            "void main(){\n" +
            " mat4 m=bone(aBone); vec4 p=m*vec4(aPosition,1.0);\n" +
            " vP=p.xyz;vN=(m*vec4(aNormal,0.0)).xyz;vUV=aUV;\n" +
            " gl_Position=uVp*p;\n" +
            "}\n";
    private static final String FRAGMENT =
            "precision mediump float;\n" +
            "uniform vec3 uEye;\n" +
            "uniform vec3 uTeam;\n" +
            "uniform vec3 uColor;\n" +
            "uniform float uKind;\n" +
            "uniform float uHit;\n" +
            "uniform sampler2D uFabric;\n" +
            "varying mediump vec3 vN;\n" +
            "varying mediump vec3 vP;\n" +
            "varying mediump vec2 vUV;\n" +
            "void main(){\n" +
            " vec3 n=normalize(vN);vec3 v=normalize(uEye-vP);\n" +
            " vec3 key=normalize(vec3(-0.48,0.85,0.55));\n" +
            " vec3 fill=normalize(vec3(0.60,0.20,-0.65));\n" +
            " vec3 base=uColor;float rough=0.74;\n" +
            " vec3 t=texture2D(uFabric,vUV).rgb;\n" +
            " if(uKind<1.5){base*=0.58+0.65*t.r;rough=t.g;}\n" +
            " if(uKind>1.5&&uKind<3.5){base*=0.86+0.24*t.b;rough=0.48+0.24*t.g;}\n" +
            " if(uKind<0.5)base=mix(base,uTeam,0.53);\n" +
            " if(uKind>3.5&&uKind<4.5){base=uTeam*(0.86+0.20*t.r);rough=0.68;}\n" +
            " if(uKind>4.5&&uKind<5.5){rough=0.18;base*=0.7+0.55*max(n.y,0.0);}\n" +
            " float kd=max(dot(n,key),0.0); float fd=max(dot(n,fill),0.0);\n" +
            " float sp=pow(max(dot(n,normalize(key+v)),0.0),mix(60.0,10.0,rough));\n" +
            " float rim=pow(1.0-max(dot(n,v),0.0),3.0);\n" +
            " vec3 rgb=base*(0.48+0.57*kd+0.24*fd+0.16*max(n.y,0.0))+vec3(sp*(0.04+0.21*(1.0-rough)))+vec3(0.13,0.20,0.26)*rim*0.22;\n" +
            " if(uKind>4.5&&uKind<5.5)rgb+=vec3(0.16,0.27,0.33)*(sp*0.65+rim*0.32);\n" +
            " rgb=pow(clamp(rgb,0.0,1.0),vec3(0.78));\n" +
            " rgb=mix(rgb,vec3(0.93,0.75,0.68),clamp(uHit,0.0,1.0)*0.23);\n" +
            " float fog=clamp((length(uEye-vP)-34.0)/92.0,0.0,0.62);\n" +
            " gl_FragColor=vec4(mix(rgb,vec3(0.46,0.66,0.82),fog),1.0);\n" +
            "}\n";

    private static final String[] MATERIALS={"uniform","fabric","armor","detail","team","visor","prop"};
    private final int[] buffers = new int[MATERIALS.length];
    private final int[] counts = new int[MATERIALS.length];
    private final float[][] colors = new float[MATERIALS.length][3];
    private final int[] texture = new int[1];
    private int program,ap,an,au,ab,uVp,uBones,uEye,uTeam,uColor,uKind,uHit,uFabric;
    final int triangleCount;

    static CharacterRenderer tryCreate(Context context) {
        try { return new CharacterRenderer(context); }
        catch (Exception e) {
            Log.e("QZKING","V5.8 soldier mesh unavailable; using legacy characters",e);
            return null;
        }
    }
    private CharacterRenderer(Context context) throws IOException {
        boolean success=false;
        try {
            // The shader uses 56 bone vectors + a view projection, safely within ES2 minimum.
            int[] max=new int[1];
            GLES20.glGetIntegerv(GLES20.GL_MAX_VERTEX_UNIFORM_VECTORS,max,0);
            if(max[0]<64)throw new IOException("Insufficient vertex uniform vectors");
            program=makeProgram();
            ap=req(GLES20.glGetAttribLocation(program,"aPosition"));
            an=req(GLES20.glGetAttribLocation(program,"aNormal"));
            au=req(GLES20.glGetAttribLocation(program,"aUV"));
            ab=req(GLES20.glGetAttribLocation(program,"aBone"));
            uVp=req(GLES20.glGetUniformLocation(program,"uVp"));
            uBones=req(GLES20.glGetUniformLocation(program,"uBones[0]"));
            uEye=req(GLES20.glGetUniformLocation(program,"uEye"));
            uTeam=req(GLES20.glGetUniformLocation(program,"uTeam"));
            uColor=req(GLES20.glGetUniformLocation(program,"uColor"));
            uKind=req(GLES20.glGetUniformLocation(program,"uKind"));
            uHit=req(GLES20.glGetUniformLocation(program,"uHit"));
            uFabric=req(GLES20.glGetUniformLocation(program,"uFabric"));

            WeaponObjModel.Model mesh=WeaponObjModel.load(context,"characters/soldier.obj");
            triangleCount=mesh.triangleCount();
            boolean[] bones=new boolean[SoldierPose.BONES];
            for(WeaponObjModel.Part part:mesh.parts) {
                int b=boneIndex(part.objectName), k=materialIndex(part.materialName);
                bones[b]=true;counts[k]+=part.vertexCount;
                colors[k][0]=((part.color>>16)&255)/255f;
                colors[k][1]=((part.color>>8)&255)/255f;
                colors[k][2]=(part.color&255)/255f;
            }
            for(boolean present:bones)if(!present)throw new IOException("Incomplete rig");
            for(int count:counts)if(count==0)throw new IOException("Incomplete material groups");
            GLES20.glGenBuffers(buffers.length,buffers,0);
            for(int k=0;k<buffers.length;k++) {
                if(buffers[k]==0)throw new IOException("VBO allocation failed");
                FloatBuffer packed=ByteBuffer.allocateDirect(counts[k]*36).order(ByteOrder.nativeOrder()).asFloatBuffer();
                for(WeaponObjModel.Part part:mesh.parts) {
                    if(materialIndex(part.materialName)!=k)continue;
                    int bone=boneIndex(part.objectName);
                    for(int i=0;i<part.vertexCount;i++){
                        int off=i*6;
                        for(int j=0;j<6;j++)packed.put(part.vertices.get(off+j));
                        packed.put(part.surface.get(off)).put(part.surface.get(off+1)).put((float)bone);
                    }
                }
                packed.position(0);
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,buffers[k]);
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER,counts[k]*36,packed,GLES20.GL_STATIC_DRAW);
                if(GLES20.glGetError()!=GLES20.GL_NO_ERROR)throw new IOException("Character upload failed");
            }
            uploadTexture(context);
            success=true;
            Log.i("QZKING","V5.8 character: "+triangleCount+" tris, "+SoldierPose.BONES+" joints, "+buffers.length+" material batches");
        } finally {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,0);
            if(!success){
                GLES20.glDeleteBuffers(buffers.length,buffers,0);
                GLES20.glDeleteTextures(1,texture,0);
                if(program!=0)GLES20.glDeleteProgram(program);
            }
        }
    }

    private void uploadTexture(Context c)throws IOException{
        GLES20.glGenTextures(1,texture,0);
        if(texture[0]==0)throw new IOException("No textile texture");
        BitmapFactory.Options op=new BitmapFactory.Options();op.inScaled=false;
        op.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap bmp;
        try(InputStream in=c.getAssets().open("characters/uniform_surface.png")){
            bmp=BitmapFactory.decodeStream(in,null,op);
        }
        if(bmp==null)throw new IOException("Textile image cannot be decoded");
        try {
            if(bmp.getWidth()!=512||bmp.getHeight()!=512)throw new IOException("Bad textile size");
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture[0]);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR_MIPMAP_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_REPEAT);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_REPEAT);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bmp,0);
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            if(GLES20.glGetError()!=GLES20.GL_NO_ERROR)throw new IOException("Textile upload failed");
        }finally{bmp.recycle();}
    }

    static int boneIndex(String n)throws IOException {
        if(n==null||!n.startsWith("Bone"))throw new IOException("Invalid bone name");
        try{int b=Integer.parseInt(n.substring(4));if(b<0||b>=SoldierPose.BONES)throw new IOException("Bone out of range");return b;}
        catch(NumberFormatException e){throw new IOException("Invalid bone index",e);}
    }
    static int materialIndex(String n)throws IOException {
        for(int i=0;i<MATERIALS.length;i++)if(MATERIALS[i].equals(n))return i;
        throw new IOException("Unrecognized character material "+n);
    }

    void begin(float[] vp,float x,float y,float z) {
        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(uVp,1,false,vp,0);
        GLES20.glUniform3f(uEye,x,y,z);
        GLES20.glUniform1i(uFabric,0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture[0]);
        GLES20.glEnableVertexAttribArray(ap);GLES20.glEnableVertexAttribArray(an);
        GLES20.glEnableVertexAttribArray(au);GLES20.glEnableVertexAttribArray(ab);
    }

    void draw(SoldierPose pose,boolean enemy,float hit,boolean hideProp) {
        GLES20.glUniformMatrix4fv(uBones,SoldierPose.BONES,false,pose.palette,0);
        if(enemy)GLES20.glUniform3f(uTeam,.70f,.18f,.13f);
        else GLES20.glUniform3f(uTeam,.105f,.40f,.78f);
        GLES20.glUniform1f(uHit,SoldierPose.clamp(hit,0,1));
        for(int k=0;k<buffers.length;k++){
            if(k==6&&hideProp)continue;
            GLES20.glUniform1f(uKind,k);
            float[] c=colors[k];GLES20.glUniform3f(uColor,c[0],c[1],c[2]);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,buffers[k]);
            GLES20.glVertexAttribPointer(ap,3,GLES20.GL_FLOAT,false,36,0);
            GLES20.glVertexAttribPointer(an,3,GLES20.GL_FLOAT,false,36,12);
            GLES20.glVertexAttribPointer(au,2,GLES20.GL_FLOAT,false,36,24);
            GLES20.glVertexAttribPointer(ab,1,GLES20.GL_FLOAT,false,36,32);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,counts[k]);
        }
    }

    void end(int restore) {
        GLES20.glDisableVertexAttribArray(ap);GLES20.glDisableVertexAttribArray(an);
        GLES20.glDisableVertexAttribArray(au);GLES20.glDisableVertexAttribArray(ab);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,0);
        GLES20.glUseProgram(restore);
    }

    private static int req(int i){if(i<0)throw new IllegalStateException("Missing character shader variable");return i;}
    private static int shader(int type,String code){
        int sh=GLES20.glCreateShader(type);if(sh==0)throw new IllegalStateException("No shader");
        GLES20.glShaderSource(sh,code);GLES20.glCompileShader(sh);int[] ok=new int[1];
        GLES20.glGetShaderiv(sh,GLES20.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0){String log=GLES20.glGetShaderInfoLog(sh);GLES20.glDeleteShader(sh);throw new IllegalStateException(log);}
        return sh;
    }
    private static int makeProgram(){
        int v=0,f=0,p=0;boolean ok=false;
        try{
            v=shader(GLES20.GL_VERTEX_SHADER,VERTEX);f=shader(GLES20.GL_FRAGMENT_SHADER,FRAGMENT);
            p=GLES20.glCreateProgram();if(p==0)throw new IllegalStateException("No program");
            GLES20.glAttachShader(p,v);GLES20.glAttachShader(p,f);GLES20.glLinkProgram(p);
            int[] status=new int[1];GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,status,0);
            if(status[0]==0)throw new IllegalStateException(GLES20.glGetProgramInfoLog(p));
            ok=true;return p;
        }finally{
            if(v!=0)GLES20.glDeleteShader(v);if(f!=0)GLES20.glDeleteShader(f);
            if(!ok&&p!=0)GLES20.glDeleteProgram(p);
        }
    }
}
