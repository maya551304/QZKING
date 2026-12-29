package com.qzking.game;

import android.opengl.Matrix;

/** Original 14-joint rigid-weight game-character skeleton. Presentation only. */
final class SoldierPose {
    static final int BONES = 14;
    final float[] palette = new float[BONES * 16];
    private final float[] root = new float[16];
    private final float[] torso = new float[16];
    private final float[] local = new float[16];
    private final float[] upper = new float[16];
    private final float[] lower = new float[16];
    private final float[] end = new float[3];
    float barY;

    static float clamp(float x, float a, float b) { return Math.max(a, Math.min(b, x)); }
    static float smooth(float x) { x=clamp(x,0,1);return x*x*(3-2*x); }
    static float sin(float x) {return (float)Math.sin(x);}
    static float cos(float x) {return (float)Math.cos(x);}
    static float len(float x,float y,float z) {return (float)Math.sqrt(x*x+y*y+z*z);}

    void update(float x,float z,float yaw,float time,float phase,float gait,float crouch,
                float fire,float hit,boolean dead,float deathAge,boolean melee) {
        gait=clamp(gait,0,1);crouch=clamp(crouch,0,1);
        fire=clamp(fire,0,1);hit=clamp(hit,0,1);
        float fall=dead?smooth(deathAge/.66f):0f;
        float hip=.865f-crouch*.185f+gait*.014f*cos(phase*2f);
        hip=hip*(1f-fall)+.23f*fall;
        Matrix.setIdentityM(root,0);
        Matrix.translateM(root,0,x,hip,z);
        Matrix.rotateM(root,0,yaw,0,1,0);
        if(dead) Matrix.rotateM(root,0,-fall*85f,1,0,0);
        put(0,root);

        // Torso/head form an actual parent-child transform chain.
        Matrix.setIdentityM(local,0);
        Matrix.translateM(local,0,0,.12f,0);
        Matrix.rotateM(local,0,gait*5f+crouch*8f+fire*2.5f-hit*7f,1,0,0);
        Matrix.rotateM(local,0,sin(phase)*gait*4f,0,1,0);
        Matrix.rotateM(local,0,hit*5f+sin(phase)*gait*2f,0,0,1);
        Matrix.multiplyMM(torso,0,root,0,local,0);
        put(1,torso);
        Matrix.setIdentityM(local,0);
        Matrix.translateM(local,0,0,.53f,0);
        Matrix.rotateM(local,0,-gait*3f+sin(time*1.9f)*1.7f,1,0,0);
        Matrix.rotateM(local,0,sin(time*1.5f)*2.5f,0,1,0);
        Matrix.multiplyMM(palette,2*16,torso,0,local,0);
        barY=palette[2*16+13]+.38f;

        // Arms: two-link constrained cosmetic pose. Both targets move with the torso
        // and the separate fictional prop, independent of gameplay aim or hit checks.
        float breath=sin(time*2f)*.009f;
        float gearBack=fire*.022f;
        Matrix.setIdentityM(local,0);
        Matrix.translateM(local,0,.085f,.288f+breath,.355f-gearBack);
        Matrix.rotateM(local,0,-fire*4f,1,0,0);
        Matrix.multiplyMM(palette,11*16,torso,0,local,0);
        if(melee) {
            solve(torso,3,4,-.282f,.46f,0,-.21f,.12f+gait*.035f,.25f+sin(phase)*gait*.08f,
                    .30f,.285f,-1,-1,0,null);
            solve(torso,5,6,.282f,.46f,0,.20f,.18f+fire*.10f,.28f+fire*.12f,
                    .30f,.285f,1,-1,0,null);
        } else {
            solve(torso,3,4,-.282f,.46f,0,-.031f,.236f+breath,.463f-gearBack,
                    .30f,.285f,-1,-1,0,null);
            solve(torso,5,6,.282f,.46f,0,.131f,.215f+breath,.33f-gearBack,
                    .30f,.285f,1,-1,0,null);
        }

        // Each leg is a hierarchical two-link chain; ankle/boot has an independent
        // world-oriented joint so the sole is not dragged into the floor by knee rotation.
        leg(7,8,12,-.13f,phase,gait,crouch,hip,fall);
        leg(9,10,13,.13f,phase+(float)Math.PI,gait,crouch,hip,fall);
    }

    private void leg(int thigh,int shin,int foot,float x,float phase,float gait,
                     float crouch,float hip,float fall) {
        float stepZ=sin(phase)*gait*.225f;
        float lift=Math.max(0f,cos(phase))*gait*.12f;
        float footY=.025f-hip+lift;
        if(fall>0f) {
            footY=-.79f+fall*.015f;
            stepZ*=1-fall;
        }
        // At rest the feet are slightly apart, independent of world-space heading.
        solve(root,thigh,shin,x,0,0,x*(1.08f+crouch*.07f),footY,stepZ,
                .43f,.43f,0,0,1,end);
        Matrix.setIdentityM(local,0);
        Matrix.translateM(local,0,end[0],end[1],end[2]);
        Matrix.rotateM(local,0,-sin(phase)*gait*7f*(1-fall),1,0,0);
        Matrix.multiplyMM(palette,foot*16,root,0,local,0);
    }

    private void put(int bone,float[] m) {System.arraycopy(m,0,palette,bone*16,16);}

    /** Two-link chain in parent space. The bend plane supplies a stable elbow/knee. */
    private void solve(float[] parent,int first,int second,
                       float sx,float sy,float sz,float tx,float ty,float tz,
                       float l1,float l2,float bx,float by,float bz,float[] actualEnd) {
        float dx=tx-sx,dy=ty-sy,dz=tz-sz;
        float raw=len(dx,dy,dz);
        if(raw<.0001f){dx=0;dy=-1;dz=0;raw=1;}
        dx/=raw;dy/=raw;dz/=raw;
        float d=clamp(raw,Math.abs(l1-l2)+.004f,l1+l2-.003f);
        float along=(l1*l1-l2*l2+d*d)/(2*d);
        float offset=(float)Math.sqrt(Math.max(0,l1*l1-along*along));
        float dot=bx*dx+by*dy+bz*dz;
        bx-=dot*dx;by-=dot*dy;bz-=dot*dz;
        float bl=len(bx,by,bz);
        if(bl<.0001f){bx=1-dx*dx;by=-dx*dy;bz=-dx*dz;bl=len(bx,by,bz);}
        if(bl<.0001f){bx=0;by=1;bz=0;bl=1;}
        bx/=bl;by/=bl;bz/=bl;
        float ex=sx+dx*along+bx*offset,ey=sy+dy*along+by*offset,ez=sz+dz*along+bz*offset;
        tx=sx+dx*d;ty=sy+dy*d;tz=sz+dz*d;
        link(upper,sx,sy,sz,ex,ey,ez);
        link(lower,ex,ey,ez,tx,ty,tz);
        Matrix.multiplyMM(palette,first*16,parent,0,upper,0);
        Matrix.multiplyMM(palette,second*16,parent,0,lower,0);
        if(actualEnd!=null){actualEnd[0]=tx;actualEnd[1]=ty;actualEnd[2]=tz;}
    }

    /** Local -Y follows the limb; +Z is stable forward, with an alternate axis at a pole. */
    private static void link(float[] m,float x,float y,float z,float ex,float ey,float ez) {
        float yx=x-ex, yy=y-ey, yz=z-ez;
        float inv=1f/Math.max(.0001f,len(yx,yy,yz));yx*=inv;yy*=inv;yz*=inv;
        float ax=0,ay=0,az=1;
        if(Math.abs(yz)>.96f){ax=1;az=0;}
        float xx=yy*az-yz*ay,xy=yz*ax-yx*az,xz=yx*ay-yy*ax;
        inv=1f/Math.max(.0001f,len(xx,xy,xz));xx*=inv;xy*=inv;xz*=inv;
        float zx=xy*yz-xz*yy,zy=xz*yx-xx*yz,zz=xx*yy-xy*yx;
        m[0]=xx;m[1]=xy;m[2]=xz;m[3]=0;
        m[4]=yx;m[5]=yy;m[6]=yz;m[7]=0;
        m[8]=zx;m[9]=zy;m[10]=zz;m[11]=0;
        m[12]=x;m[13]=y;m[14]=z;m[15]=1;
    }
}
