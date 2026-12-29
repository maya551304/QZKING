package com.qzking.game;

import android.graphics.Color;
import android.opengl.GLES20;
import android.opengl.Matrix;
import android.util.Log;

import java.nio.FloatBuffer;

/**
 * V5.4 shared, opaque OBJ material pass. Uses the original interleaved
 * position/normal layout (6 floats, 24 bytes). No change to world rendering.
 */
final class ObjMaterialRenderer {
    private static final String VERTEX =
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aNormal;\n" +
            "uniform mat4 uMvp;\n" +
            "uniform mat4 uModel;\n" +
            "varying mediump vec3 vNormal;\n" +
            "varying mediump vec3 vPosition;\n" +
            "void main(){\n" +
            " vPosition=(uModel*vec4(aPosition,1.0)).xyz;\n" +
            " vNormal=(uModel*vec4(aNormal,0.0)).xyz;\n" +
            " gl_Position=uMvp*vec4(aPosition,1.0);\n" +
            "}\n";

    // Analytic studio lighting approximation, not a PBR or texture pipeline.
    // The OBJ transforms use uniform scale, so mat3(uModel) normals are valid.
    private static final String FRAGMENT =
            "precision mediump float;\n" +
            "uniform vec3 uEye;\n" +
            "uniform vec3 uDiffuse;\n" +
            "uniform vec3 uAmbient;\n" +
            "uniform vec3 uSpecular;\n" +
            "uniform float uShininess;\n" +
            "varying mediump vec3 vNormal;\n" +
            "varying mediump vec3 vPosition;\n" +
            "void main(){\n" +
            " vec3 n=normalize(vNormal);\n" +
            " vec3 v=normalize(uEye-vPosition);\n" +
            " vec3 key=normalize(vec3(-0.48,0.80,0.46));\n" +
            " vec3 fill=normalize(vec3(0.72,0.25,-0.64));\n" +
            " float ndk=max(dot(n,key),0.0);\n" +
            " float ndf=max(dot(n,fill),0.0);\n" +
            " float sky=clamp(n.y*0.5+0.5,0.0,1.0);\n" +
            " float s1=pow(max(dot(n,normalize(key+v)),0.0),uShininess)*ndk;\n" +
            " float s2=pow(max(dot(n,normalize(fill+v)),0.0),max(2.0,uShininess*0.56))*ndf;\n" +
            " float edge=pow(1.0-clamp(dot(n,v),0.0,1.0),3.0);\n" +
            " vec3 diffuse=uDiffuse*(vec3(0.24+0.17*sky)+0.72*ndk*vec3(1.0,0.96,0.90)+0.24*ndf*vec3(0.78,0.91,1.0));\n" +
            " vec3 light=diffuse+uAmbient*0.65+uSpecular*(0.70*s1+0.32*s2+0.075*edge);\n" +
            " vec3 displayColor=pow(clamp(light,0.0,1.0),vec3(0.68));\n" +
            " gl_FragColor=vec4(displayColor,1.0);\n" +
            "}\n";

    private final int program, ap, an, umvp, umodel, ueye, udiffuse, uambient, uspecular, ushine;
    private final float[] mvp = new float[16];

    static ObjMaterialRenderer tryCreate() {
        try {
            return new ObjMaterialRenderer();
        } catch (RuntimeException e) {
            Log.e("QZKING", "V5.4 OBJ material shader unavailable; keep baseline drawing", e);
            return null;
        }
    }

    private ObjMaterialRenderer() {
        int v = 0, f = 0, p = 0;
        try {
            v = compile(GLES20.GL_VERTEX_SHADER, VERTEX);
            f = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT);
            p = GLES20.glCreateProgram();
            if (p == 0) throw new IllegalStateException("glCreateProgram failed");
            GLES20.glAttachShader(p, v);
            GLES20.glAttachShader(p, f);
            GLES20.glLinkProgram(p);
            int[] status = new int[1];
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0);
            if (status[0] == 0) throw new IllegalStateException(GLES20.glGetProgramInfoLog(p));
            program = p;
            ap = require(GLES20.glGetAttribLocation(p, "aPosition"), "aPosition");
            an = require(GLES20.glGetAttribLocation(p, "aNormal"), "aNormal");
            umvp = require(GLES20.glGetUniformLocation(p, "uMvp"), "uMvp");
            umodel = require(GLES20.glGetUniformLocation(p, "uModel"), "uModel");
            ueye = require(GLES20.glGetUniformLocation(p, "uEye"), "uEye");
            udiffuse = require(GLES20.glGetUniformLocation(p, "uDiffuse"), "uDiffuse");
            uambient = require(GLES20.glGetUniformLocation(p, "uAmbient"), "uAmbient");
            uspecular = require(GLES20.glGetUniformLocation(p, "uSpecular"), "uSpecular");
            ushine = require(GLES20.glGetUniformLocation(p, "uShininess"), "uShininess");
            p = 0; // retain successfully linked program
        } finally {
            if (v != 0) GLES20.glDeleteShader(v);
            if (f != 0) GLES20.glDeleteShader(f);
            if (p != 0) GLES20.glDeleteProgram(p);
        }
    }

    private static int require(int index, String name) {
        if (index < 0) throw new IllegalStateException("Missing shader location: " + name);
        return index;
    }

    private static int compile(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        if (shader == 0) throw new IllegalStateException("glCreateShader failed");
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) {
            String error = GLES20.glGetShaderInfoLog(shader);
            GLES20.glDeleteShader(shader);
            throw new IllegalStateException(error);
        }
        return shader;
    }

    void begin(float x, float y, float z) {
        GLES20.glUseProgram(program);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glUniform3f(ueye, x, y, z);
        GLES20.glEnableVertexAttribArray(ap);
        GLES20.glEnableVertexAttribArray(an);
    }

    void draw(WeaponObjModel.Part part, float[] model, float[] vp, int color) {
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        GLES20.glUniformMatrix4fv(umvp, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(umodel, 1, false, model, 0);
        WeaponObjModel.Material m = part.material;
        GLES20.glUniform3f(udiffuse, Color.red(color)/255f,
                Color.green(color)/255f, Color.blue(color)/255f);
        GLES20.glUniform3f(uambient, m.ar, m.ag, m.ab);
        GLES20.glUniform3f(uspecular, m.sr, m.sg, m.sb);
        GLES20.glUniform1f(ushine, m.shininess);
        FloatBuffer positions = part.vertices.duplicate();
        positions.position(0);
        FloatBuffer normals = part.vertices.duplicate();
        normals.position(3);
        GLES20.glVertexAttribPointer(ap, 3, GLES20.GL_FLOAT, false, 24, positions);
        GLES20.glVertexAttribPointer(an, 3, GLES20.GL_FLOAT, false, 24, normals);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, part.vertexCount);
    }

    void end(int restoreProgram) {
        GLES20.glDisableVertexAttribArray(ap);
        GLES20.glDisableVertexAttribArray(an);
        GLES20.glUseProgram(restoreProgram);
    }
}
