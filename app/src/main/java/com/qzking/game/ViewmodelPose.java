package com.qzking.game;

import android.opengl.Matrix;

/** Cosmetic viewmodel rig. Only transforms visual meshes; no hit detection or game-state changes. */
final class ViewmodelPose {
    final float[] weapon = new float[16];
    final float[] rightHand = new float[16], leftHand = new float[16];
    final float[] rightSleeve = new float[16], leftSleeve = new float[16];
    private final float[] handLocal = new float[16];
    boolean showLeft;

    static float clamp(float x, float a, float b) { return Math.max(a, Math.min(b,x)); }
    static float smooth(float a,float b,float x) {
        float t=clamp((x-a)/(b-a),0f,1f); return t*t*(3f-2f*t);
    }
    static float mix(float a,float b,float t) { return a+(b-a)*t; }
    static float sin(float x) { return (float)Math.sin(x); }

    void update(int type,int family,boolean shotgun,float aim,float sprint,float movement,
                float walk,float idle,float kick,float switchAnim,float reload,float knifeSwing,
                float swayX,float swayY) {
        // Type constants: 0 sniper, 1 rifle, 2 pistol, 3 knife.
        boolean knife=type==3, pistol=type==2;
        float ads=smooth(0f,1f,aim);
        float run=clamp(sprint,0f,1f)*(1f-ads)*movement;
        float reloadArc=sin(reload*(float)Math.PI);
        float switchDrop=.21f*smooth(0f,1f,switchAnim);
        float bob=movement*(1f-ads*.84f);
        float impulse=kick*kick;
        float ox=mix(knife?.31f:.29f,.015f,ads)+run*.13f
                +sin(walk*.5f)*.015f*bob+swayX*.005f*(1f-ads*.8f);
        float oy=mix(knife?-.31f:-.245f,-.24f,ads)-run*.12f
                +Math.abs(sin(walk))*.021f*bob+sin(idle*1.7f)*.004f
                -reloadArc*.048f-switchDrop+swayY*.003f*(1f-ads*.8f);
        float oz=mix(knife?-.72f:(pistol?-.83f:-.88f),-.75f,ads)
                +impulse*.078f-run*.045f;
        Matrix.setIdentityM(weapon,0);
        Matrix.translateM(weapon,0,ox,oy,oz);
        Matrix.rotateM(weapon,0,impulse*(type==0?8f:5.5f)+reloadArc*9f+
                switchDrop*40f+run*13f-swayY*(1f-ads*.85f),1,0,0);
        Matrix.rotateM(weapon,0,sin(walk*.5f)*bob*1.8f-run*11f+
                swayX*(1f-ads*.85f)+(1f-ads)*6.5f,0,1,0);
        Matrix.rotateM(weapon,0,sin(walk)*bob*2.0f+run*9f-reloadArc*8f-(1f-ads)*3f,0,0,1);
        if(knife) {
            Matrix.rotateM(weapon,0,-knifeSwing*48f,0,1,0);
            Matrix.rotateM(weapon,0,knifeSwing*14f,1,0,0);
        }

        // Authored visual attachment points in the existing meshes' local game-space.
        float rightX=0f,rightY=-.265f,rightZ=.105f;
        float leftX=0f,leftY=-.025f,leftZ=-.60f;
        if (type==1 && !shotgun && family==0) {
            rightZ=-.040f; leftZ=-.89f;
        } else if (type==1 && family==3 && !shotgun) {
            rightZ=-.025f;leftZ=-.61f;
        } else if (shotgun) {
            rightZ=-.02f;leftZ=-.43f;leftY=-.09f;
        } else if (type==0) {
            leftZ=-.60f;
        } else if (pistol) {
            rightY=-.195f;rightZ=.188f;
            leftX=-.028f;leftY=-.255f;leftZ=.125f;
        } else if (knife) {
            rightY=-.030f;rightZ=.15f;
        }

        Matrix.setIdentityM(handLocal,0);
        Matrix.translateM(handLocal,0,rightX,rightY,rightZ);
        if(knife) Matrix.rotateM(handLocal,0,-90f,1,0,0);
        else Matrix.rotateM(handLocal,0,8f,1,0,0);
        float rs=knife?.88f:(pistol?.96f:1f);
        Matrix.scaleM(handLocal,0,rs,rs,rs);
        Matrix.multiplyMM(rightHand,0,weapon,0,handLocal,0);

        showLeft=!knife;
        if(showLeft) {
            // A continuous, stylized off-hand gesture during the existing reload timer.
            // This animation does not control ammunition, weapon function, or shot timing.
            float travel=smooth(.08f,.32f,reload)*(1f-smooth(.62f,.92f,reload));
            float dip=sin(reload*(float)Math.PI)*travel;
            float gestureZ=pistol?.17f:(type==1 && family==0 && !shotgun?-.51f:-.19f);
            float gestureY=pistol?-.42f:-.34f;
            Matrix.setIdentityM(handLocal,0);
            Matrix.translateM(handLocal,0,leftX-travel*.085f,
                    mix(leftY,gestureY,travel)-dip*.04f,mix(leftZ,gestureZ,travel));
            Matrix.rotateM(handLocal,0,pistol?62f:travel*38f,1,0,0);
            Matrix.rotateM(handLocal,0,travel*23f,0,1,0);
            Matrix.rotateM(handLocal,0,pistol?-19f:travel*-23f,0,0,1);
            float ls=pistol?.85f:1f;
            Matrix.scaleM(handLocal,0,ls,ls,ls);
            Matrix.multiplyMM(leftHand,0,weapon,0,handLocal,0);
        }
        // Continuous sleeve links from each moving wrist to a point beyond the camera edge.
        // Camera-space anchors are fixed; the arm direction follows the hand motion.
        connect(rightSleeve,rightHand,.14f,-.06f,.145f,.55f,-.65f,-.12f);
        if(showLeft)connect(leftSleeve,leftHand,-.135f,-.125f,.15f,-.39f,-.69f,-.28f);
    }

    private static void connect(float[] out,float[] hand,float wx,float wy,float wz,
                                float ex,float ey,float ez) {
        float x=hand[0]*wx+hand[4]*wy+hand[8]*wz+hand[12];
        float y=hand[1]*wx+hand[5]*wy+hand[9]*wz+hand[13];
        float z=hand[2]*wx+hand[6]*wy+hand[10]*wz+hand[14];
        float dx=ex-x,dy=ey-y,dz=ez-z;
        float length=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        length=Math.max(.08f,length);
        float zx=dx/length,zy=dy/length,zz=dz/length;
        // orthonormal frame with no Euler singularities; fallback axis if parallel.
        float ax=0,ay=1,az=0;
        if(Math.abs(zy)>.96f){ax=1;ay=0;}
        float xx=ay*zz-az*zy,xy=az*zx-ax*zz,xz=ax*zy-ay*zx;
        float inv=1f/(float)Math.sqrt(Math.max(.000001f,xx*xx+xy*xy+xz*xz));
        xx*=inv;xy*=inv;xz*=inv;
        float yx=zy*xz-zz*xy, yy=zz*xx-zx*xz, yz=zx*xy-zy*xx;
        // Bring sleeve wrist just into the glove to hide the seam.
        out[0]=xx;out[1]=xy;out[2]=xz;out[3]=0;
        out[4]=yx;out[5]=yy;out[6]=yz;out[7]=0;
        out[8]=dx;out[9]=dy;out[10]=dz;out[11]=0;
        out[12]=x;out[13]=y;out[14]=z;out[15]=1;
    }
}
