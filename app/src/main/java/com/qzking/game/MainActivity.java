package com.qzking.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.SystemClock;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {

    static final String[] RANKS = {
        "青铜", "白银", "黄金",
        "白金", "钻石", "星射", "王者"
    };

    static final String[] GRADES = {
        "Z", "F", "E", "D", "C", "B", "A"
    };

    static final String[] QUALITY = {
        "废品", "普通", "优良",
        "稀有", "史诗", "传说", "神话"
    };

    static final int[] COLORS = {
        0xFF909090,
        0xFFE0E0E0,
        0xFF42E66C,
        0xFF389BFF,
        0xFFBC65FF,
        0xFFFFC342,
        0xFFFF4040
    };

    final int BG = 0xFF101827;
    final int PANEL = 0xFF202D40;
    final int CYAN = 0xFF43DFFF;

    ArrayList<Weapon> weapons = new ArrayList<>();

    SharedPreferences save;

    int points;
    int equipped;

    GameView game;

    @Override
    public void onCreate(Bundle state) {

        super.onCreate(state);

        getWindow().addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        );

        immersive();

        save = getSharedPreferences(
            "QZKING_SAVE", MODE_PRIVATE
        );

        points = Math.max(
            0, save.getInt("points", 0)
        );

        createWeapons();

        equipped = Math.max(
            0,
            Math.min(
                weapons.size() - 1,
                save.getInt("equipped", 0)
            )
        );

        if (weapons.get(equipped).grade > rank()) {
            equipped = 0;
        }

        showMenu();
    }

    void immersive() {

        getWindow().getDecorView()
            .setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );
    }

    int rank() {
        return Math.min(6, points / 100);
    }

    void saveGame() {

        save.edit()
            .putInt("points", points)
            .putInt("equipped", equipped)
            .apply();
    }

    // 武器数据

    class Weapon {

        int id;
        int grade;
        int type;
        int damage;
        int magazine;
        int interval;
        int reloadTime;
        int style;

        float range;

        String name;

        Weapon(
            int id,
            String name,
            int type,
            int grade
        ) {

            this.id = id;
            this.name = name;
            this.type = type;
            this.grade = grade;

            style = id % 10;

            switch (type) {

                case 0:
                    damage = 55 + grade * 5;
                    magazine = 5;
                    interval = 750;
                    range = 1100;
                    break;

                case 1:
                    damage = 20 + grade * 3;
                    magazine = 30;
                    interval = 130;
                    range = 650;
                    break;

                case 2:
                    damage = 25 + grade * 3;
                    magazine = 12;
                    interval = 280;
                    range = 500;
                    break;

                default:
                    damage = 40 + grade * 5;
                    magazine = 1;
                    interval = 450;
                    range = 85;
                    break;
            }

            reloadTime = 1300;
        }

        String typeName() {

            return new String[]{
                "狙击枪",
                "突击步枪",
                "手枪",
                "刀具"
            }[type];
        }
    }

    void addWeapons(
        String prefix,
        int type,
        String names,
        int[] distribution
    ) {

        String[] list = names.split(",");

        int index = 0;

        for (int grade = 0; grade < 7; grade++) {

            for (
                int j = 0;
                j < distribution[grade];
                j++
            ) {

                if (index >= list.length) return;

                weapons.add(
                    new Weapon(
                        weapons.size() + 1,
                        prefix + "-" +
                        String.format(
                            Locale.US,
                            "%02d",
                            index + 1
                        ) + " " + list[index],
                        type,
                        grade
                    )
                );

                index++;
            }
        }
    }

    void createWeapons() {

        weapons.clear();

        // 100种狙击枪

        addWeapons(
            "S", 0,

            "铁管,灰鼠,荒原,老兵,黑木," +
            "沙虫,铁锈,猎犬,枯叶,游民," +

            "灰狼,山猫,黑鸦,沙狐,铁鹰," +
            "寒风,夜行者,雪原,荒漠猎手,苍狼," +

            "黑豹,银狐,冰刺,赤羽,幽灵," +
            "冷月,雷鸟,暗影,风暴,白狼," +
            "猎鹰,毒蝎,夜鹰,银翼,赤瞳," +

            "极寒,破晓,黑曜石,冰霜,天狼," +
            "雷霆,暗夜猎手,深渊,苍穹,烈焰," +
            "幻影,星辰,追猎者,银月,冥狼," +

            "赤龙,冰龙,雷龙,黑龙,白龙," +
            "星陨,寒星,夜幕,极光,天启," +
            "裁决,逐日,追月,流星,破空," +
            "虚空,黑凤凰,银色风暴,永夜,黎明之眼," +

            "死神之眼,天罚,冰封王座,雷霆之怒," +
            "赤焰凤凰,深渊之瞳,星空猎手,暗影君主," +
            "极地之王,苍龙之息,黑暗裁决,幻境之眼," +
            "银翼天使,星河破晓,末日余晖,永恒之夜," +
            "神圣之光,终极猎手,混沌之眼,虚空裁决," +

            "创世神,灭世之星,星河主宰,永恒龙皇," +
            "时空裂变,神域裁决,宇宙之眼,无限终焉," +
            "混沌至尊,王者天启",

            new int[]{10,10,15,15,20,20,10}
        );

        // 50种突击步枪

        addWeapons(
            "AR", 1,

            "铁拳,废土,灰熊,野火,黑石," +
            "猎豹,野狼,战犬,赤蛇,沙暴," +

            "银狼,狂风,火狐,雷蛇,黑虎,冰狼,战鹰," +

            "暗刃,赤焰,风雷,银龙,夜魔,狂鲨,铁甲,雷暴," +

            "星火,苍龙,炎龙,冰魄,雷神," +
            "黑骑士,白骑士,暗夜之刃,机械战神,末日先锋," +

            "黄金战龙,烈焰战神,冰霜巨龙,雷霆骑士," +
            "暗黑天使,星空先锋,虚空战士,地狱火," +
            "永恒守卫,混沌先锋," +

            "创世战神,至尊龙皇,银河主宰,无限风暴,王者之怒",

            new int[]{5,5,7,8,10,10,5}
        );

        // 20种手枪

        addWeapons(
            "P", 2,

            "小铁拳,灰影,黑蛇,赤蝎," +
            "银蛇,沙鹰,夜狐," +
            "冰刺,雷鸣,黑鹰," +
            "火凤凰,银色裁决,幽灵之牙,赤龙之息," +
            "黄金之鹰,雷神之怒,暗夜审判,星辰之光," +
            "神罚,王者裁决",

            new int[]{2,2,3,3,4,4,2}
        );

        // 30种刀具

        addWeapons(
            "K", 3,

            "铁片刀,生锈小刀,废土短刀," +
            "普通匕首,黑铁短刀,猎人之刃," +
            "银色匕首,蝴蝶之刃,狼牙刀,黑蛇之刃," +
            "赤蝎之刃,暗影爪刀,寒冰短刀,烈焰战刀," +
            "银月弯刀,雷霆之刃,黑曜战刀,赤龙战刃," +
            "幽灵双刃,冰霜之牙," +
            "黄金龙刃,凤凰之刃,暗夜魔刃,天使之翼," +
            "深渊魔刀,星空之刃," +
            "神龙裁决,混沌魔刃,创世神剑,王者永恒之刃",

            new int[]{3,3,4,4,6,6,4}
        );
    }

    // PART 1 END

// PART 2 START

    void box(Canvas c, Paint p,
             float l, float t, float r, float b,
             int color) {

        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(
            new RectF(l,t,r,b),3,3,p
        );
    }

    void polygon(Canvas c, Paint p,
                 int color, float... xy) {

        Path path = new Path();
        path.moveTo(xy[0],xy[1]);

        for(int i=2;i<xy.length;i+=2){
            path.lineTo(xy[i],xy[i+1]);
        }

        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(path,p);
    }

    // 武器美术绘制

    void drawWeapon(Canvas c, Paint p,
                    Weapon w, float x, float y,
                    float scale, float angle) {

        c.save();
        c.translate(x,y);
        c.rotate(angle);
        c.scale(scale,scale);

        int accent=COLORS[w.grade];
        int metal=0xFF414D5D;
        int dark=0xFF151D28;
        int light=0xFF8192A5;

        float variant=w.style;

        if(w.grade==0){
            metal=0xFF665A50;
        }

        if(w.grade>=5){
            metal=0xFF38475C;
        }

        // 传说与神话武器发光

        if(w.grade>=5){

            int alpha=45+(int)(
                35*(1+Math.sin(
                    SystemClock.elapsedRealtime()/180.0
                ))
            );

            p.setStyle(Paint.Style.FILL);

            p.setColor(Color.argb(
                alpha,
                Color.red(accent),
                Color.green(accent),
                Color.blue(accent)
            ));

            c.drawOval(
                new RectF(-48,-24,115,28),p
            );
        }

        switch(w.type){

            // 狙击枪外观

            case 0:

                polygon(c,p,metal,
                    -45,-9,
                    -16,-12,
                    -8,8,
                    -38,12,
                    -45,5
                );

                box(c,p,-18,-11,43,11,metal);

                box(c,p,40,-5,
                    95+variant*2,5,dark);

                box(c,p,92+variant*2,-9,
                    108+variant*2,9,light);

                box(c,p,-8,-23,30,-15,dark);

                box(c,p,-13,-26,-5,-12,light);

                box(c,p,28,-26,37,-12,light);

                polygon(c,p,dark,
                    0,8,15,8,
                    10,29,-2,26
                );

                box(c,p,19,9,30,23,metal);

                box(c,p,-12,-8,38,-5,accent);

                if(w.style%2==0){

                    polygon(c,p,accent,
                        38,-13,58,-8,
                        43,3,31,0
                    );
                }

                break;

            // 突击步枪外观

            case 1:

                polygon(c,p,dark,
                    -40,-9,-13,-11,
                    -5,10,-35,13
                );

                box(c,p,-15,-13,40,12,metal);

                box(c,p,38,-7,
                    65+variant*2,7,dark);

                box(c,p,64+variant*2,-10,
                    76+variant*2,10,light);

                polygon(c,p,metal,
                    8,9,25,9,
                    32,31,18,34
                );

                polygon(c,p,dark,
                    -6,9,5,9,
                    0,28,-12,26
                );

                box(c,p,2,-20,23,-14,dark);

                box(c,p,-10,-9,37,-5,accent);

                for(int i=0;i<3;i++){

                    box(c,p,
                        26+i*6,-2,
                        29+i*6,5,light
                    );
                }

                break;

            // 手枪外观

            case 2:

                box(c,p,-12,-12,
                    32+variant*2,4,metal);

                box(c,p,-10,-7,
                    28+variant*2,-4,accent);

                polygon(c,p,dark,
                    -10,3,9,3,
                    3,29,-13,29
                );

                box(c,p,25+variant*2,-8,
                    39+variant*2,0,light);

                for(int i=0;i<4;i++){

                    box(c,p,
                        -7+i*3,-11,
                        -6+i*3,-5,dark
                    );
                }

                break;

            // 刀具外观

            case 3:

                box(c,p,-35,-7,-5,7,dark);

                box(c,p,-8,-15,0,15,accent);

                polygon(c,p,light,
                    0,-10,
                    35+variant*3,-15,
                    67+variant*3,0,
                    30+variant*3,11,
                    0,8
                );

                polygon(c,p,accent,
                    0,-4,
                    35+variant*3,-8,
                    67+variant*3,0,
                    25,4
                );

                for(int i=0;i<5;i++){

                    box(c,p,
                        -32+i*5,-6,
                        -30+i*5,6,metal
                    );
                }

                break;
        }

        // 每把武器的独立装饰

        Random detail=new Random(w.id*973L);

        for(int i=0;i<5;i++){

            float dx=detail.nextInt(24);
            float dy=detail.nextInt(8)-4;

            p.setColor(accent);

            c.drawCircle(
                dx,dy,
                0.8f+detail.nextFloat(),p
            );
        }

        // A级专属金色标志

        if(w.grade==6){

            polygon(c,p,0xFFFFD76A,
                4,-14,
                10,-22,
                16,-14,
                10,-7
            );
        }

        c.restore();
    }

    // 游戏界面基础组件

    LinearLayout page(){

        LinearLayout root=new LinearLayout(this);

        root.setOrientation(
            LinearLayout.VERTICAL
        );

        root.setPadding(20,12,20,12);
        root.setBackgroundColor(BG);

        return root;
    }

    TextView label(String value,int size,int color){

        TextView t=new TextView(this);

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(5,5,5,5);

        return t;
    }

    void button(LinearLayout root,
                String value,Runnable action){

        Button b=new Button(this);

        b.setText(value);
        b.setTextColor(Color.WHITE);

        b.setBackgroundTintList(
            android.content.res.ColorStateList
                .valueOf(PANEL)
        );

        b.setOnClickListener(
            v->action.run()
        );

        root.addView(b);
    }

    // 游戏大厅

    void showMenu(){

        if(game!=null){
            game.active=false;
            game=null;
        }

        LinearLayout root=page();

        root.addView(
            label("QZKING",36,CYAN)
        );

        root.addView(
            label(
                "竞技射击 · V2.0.1",
                15,Color.WHITE
            )
        );

        root.addView(
            label(
                RANKS[rank()]+" | 积分 "+points,
                22,COLORS[rank()]
            )
        );

        LinearLayout content=
            new LinearLayout(this);

        content.setOrientation(
            LinearLayout.HORIZONTAL
        );

        LinearLayout left=page();
        LinearLayout right=page();

        content.addView(
            left,
            new LinearLayout.LayoutParams(0,-1,1)
        );

        content.addView(
            right,
            new LinearLayout.LayoutParams(0,-1,1)
        );

        button(left,
            "普通竞技 · 青铜—黄金",
            ()->startGame(0)
        );

        button(left,
            "中级竞技 · 黄金—钻石",
            ()->startGame(1)
        );

        button(left,
            "高级竞技 · 钻石—王者",
            ()->startGame(2)
        );

        button(left,
            "离线训练场",
            ()->startGame(3)
        );

        Weapon current=weapons.get(equipped);

        right.addView(
            label(current.name,
                18,COLORS[current.grade])
        );

        right.addView(
            new WeaponPreview(this,current),
            new LinearLayout.LayoutParams(-1,0,1)
        );

        button(right,
            "武器仓库 · "+weapons.size()+"种",
            this::showWeapons
        );

        button(right,
            "段位晋升说明",
            this::showRanks
        );

        root.addView(
            content,
            new LinearLayout.LayoutParams(-1,0,1)
        );

        setContentView(root);
        immersive();
    }

    // 段位晋升说明

    void showRanks(){

        StringBuilder s=new StringBuilder();

        for(int i=0;i<7;i++){

            s.append(RANKS[i])
             .append("：")
             .append(i*100)
             .append("积分，解锁")
             .append(GRADES[i])
             .append("级武器\n");
        }

        s.append("\n段位不可手动选择。");
        s.append("\n竞技胜利后获得积分。");
        s.append("\n训练场不增加积分。");

        new AlertDialog.Builder(this)
            .setTitle("自动段位晋升")
            .setMessage(s.toString())
            .setPositiveButton("确定",null)
            .show();
    }

    // 武器预览组件

    class WeaponPreview extends View{

        Paint paint=new Paint(
            Paint.ANTI_ALIAS_FLAG
        );

        Weapon weapon;

        WeaponPreview(Context context,
                      Weapon weapon){

            super(context);
            this.weapon=weapon;
        }

        @Override
        protected void onDraw(Canvas c){

            super.onDraw(c);

            c.drawColor(0xFF172234);

            paint.setColor(0xFF26364A);
            paint.setStrokeWidth(1);

            for(int x=0;x<getWidth();x+=25){

                c.drawLine(
                    x,0,x,getHeight(),paint
                );
            }

            for(int y=0;y<getHeight();y+=25){

                c.drawLine(
                    0,y,getWidth(),y,paint
                );
            }

            float scale=Math.min(
                getWidth()/205f,
                getHeight()/85f
            );

            drawWeapon(
                c,paint,weapon,
                getWidth()*0.38f,
                getHeight()*0.48f,
                scale,-8
            );

            if(weapon.grade>=5){

                postInvalidateDelayed(40);
            }
        }
    }

    // 武器仓库

    void showWeapons(){

        LinearLayout root=page();

        root.addView(
            label(
                "武器仓库 · "+weapons.size()+"种",
                24,CYAN
            )
        );

        String[] types={
            "全部武器",
            "狙击枪",
            "突击步枪",
            "手枪",
            "刀具"
        };

        Spinner filter=new Spinner(this);

        filter.setAdapter(
            new ArrayAdapter<>(
                this,
                android.R.layout
                    .simple_spinner_dropdown_item,
                types
            )
        );

        root.addView(filter);

        ScrollView scroll=new ScrollView(this);

        LinearLayout list=new LinearLayout(this);

        list.setOrientation(
            LinearLayout.VERTICAL
        );

        scroll.addView(list);

        root.addView(
            scroll,
            new LinearLayout.LayoutParams(-1,0,1)
        );

        filter.setOnItemSelectedListener(
            new AdapterView.OnItemSelectedListener(){

                @Override
                public void onNothingSelected(
                    AdapterView<?> parent
                ){}

                @Override
                public void onItemSelected(
                    AdapterView<?> parent,
                    View view,
                    int position,
                    long id
                ){

                    list.removeAllViews();

                    for(int i=0;
                        i<weapons.size();i++){

                        Weapon w=weapons.get(i);

                        if(position!=0 &&
                           w.type!=position-1){

                            continue;
                        }

                        final int index=i;

                        LinearLayout row=
                            new LinearLayout(
                                MainActivity.this
                            );

                        row.setOrientation(
                            LinearLayout.HORIZONTAL
                        );

                        row.setPadding(5,5,5,5);

                        row.addView(
                            new WeaponPreview(
                                MainActivity.this,w
                            ),
                            new LinearLayout.LayoutParams(
                                210,95
                            )
                        );

                        TextView info=label(
                            "["+GRADES[w.grade]+"] "+
                            w.name+
                            "\n"+w.typeName()+
                            " · "+QUALITY[w.grade]+
                            "\n"+
                            (
                                equipped==i
                                ? "已装备"
                                : w.grade<=rank()
                                ? "可装备"
                                : "未解锁"
                            ),
                            15,
                            COLORS[w.grade]
                        );

                        row.addView(
                            info,
                            new LinearLayout.LayoutParams(
                                0,95,1
                            )
                        );

                        row.setOnClickListener(
                            v->weaponDetails(index)
                        );

                        list.addView(row);
                    }
                }
            }
        );

        button(root,
            "返回大厅",
            this::showMenu
        );

        setContentView(root);
    }

    // 武器详情

    void weaponDetails(int index){

        Weapon w=weapons.get(index);

        LinearLayout panel=page();

        panel.addView(
            new WeaponPreview(this,w),
            new LinearLayout.LayoutParams(-1,180)
        );

        panel.addView(
            label(
                "等级："+GRADES[w.grade]+
                "\n品质："+QUALITY[w.grade]+
                "\n游戏伤害："+w.damage+
                "\n弹匣："+(
                    w.type==3
                    ? "无需弹药"
                    : String.valueOf(w.magazine)
                )+
                "\n解锁段位："+RANKS[w.grade],
                17,Color.WHITE
            )
        );

        AlertDialog.Builder d=
            new AlertDialog.Builder(this);

        d.setTitle(w.name);
        d.setView(panel);

        if(w.grade<=rank()){

            d.setPositiveButton(
                "装备",
                (dialog,which)->{

                    equipped=index;
                    saveGame();
                    showWeapons();
                }
            );

        }else{

            d.setMessage(
                "尚未解锁，需要达到"+
                RANKS[w.grade]+"段位。"
            );
        }

        d.setNegativeButton("关闭",null);
        d.show();
    }

    // 竞技模式准入限制

    void startGame(int mode){

        int r=rank();

        boolean allowed=
            mode==3 ||
            (mode==0 && r<=2) ||
            (mode==1 && r>=2 && r<=4) ||
            (mode==2 && r>=4);

        if(!allowed){

            new AlertDialog.Builder(this)
                .setTitle("竞技模式未开放")
                .setMessage(
                    "当前段位不符合该模式要求。"
                )
                .setPositiveButton("确定",null)
                .show();

            return;
        }

        if(game!=null){

            game.active=false;
        }

        game=new GameView(this,mode);

        setContentView(game);
        immersive();
    }

    // PART 2 END

    
    // PART 3 START

    // 机器人敌人

    class Enemy {

        float x,y;
        int hp=100;
        long attack=0;

        Enemy(float x,float y){

            this.x=x;
            this.y=y;
        }
    }

    // 特效粒子

    class Particle {

        float x,y,vx,vy,life;
        int color;

        Particle(float x,float y,
                 float vx,float vy,
                 int color){

            this.x=x;
            this.y=y;
            this.vx=vx;
            this.vy=vy;
            this.color=color;

            life=0.35f;
        }
    }

    // 游戏战斗引擎

    class GameView extends View {

        Paint p=new Paint(
            Paint.ANTI_ALIAS_FLAG
        );

        Random random=new Random();

        ArrayList<Enemy> enemies=
            new ArrayList<>();

        ArrayList<RectF> walls=
            new ArrayList<>();

        ArrayList<Particle> particles=
            new ArrayList<>();

        Weapon weapon;

        int mode;
        int hp=100;
        int kills=0;
        int ammo;
        int targetKills;

        float px=640;
        float py=360;

        float aimX=900;
        float aimY=360;

        float joyX=0;
        float joyY=0;

        float shotX;
        float shotY;

        int movePointer=-1;
        int aimPointer=-1;

        boolean active=true;
        boolean firing=false;
        boolean reloading=false;
        boolean paused=false;

        long reloadUntil;
        long lastShot;
        long lastFrame;
        long flashUntil;
        long startTime;
        long pauseTime;

        GameView(Context context,int mode){

            super(context);

            this.mode=mode;

            weapon=weapons.get(equipped);

            ammo=weapon.magazine;

            targetKills=
                mode==3
                ?999999
                :10+mode*5;

            startTime=
                SystemClock.elapsedRealtime();

            createMap();

            for(int i=0;
                i<5+Math.min(mode,2);i++){

                spawn();
            }
        }

        // 创建竞技地图

        void createMap(){

            walls.clear();

            walls.add(
                new RectF(220,160,370,230)
            );

            walls.add(
                new RectF(900,160,1050,230)
            );

            walls.add(
                new RectF(220,490,370,560)
            );

            walls.add(
                new RectF(900,490,1050,560)
            );

            walls.add(
                new RectF(570,80,710,145)
            );

            walls.add(
                new RectF(570,575,710,640)
            );
        }

        // 计算距离

        float dist(float x1,float y1,
                   float x2,float y2){

            return (float)Math.hypot(
                x2-x1,y2-y1
            );
        }

        // 地图碰撞检测

        boolean blocked(float x,float y,float r){

            if(x<r || x>1280-r ||
               y<r || y>720-r){

                return true;
            }

            for(RectF wall:walls){

                if(x+r>wall.left &&
                   x-r<wall.right &&
                   y+r>wall.top &&
                   y-r<wall.bottom){

                    return true;
                }
            }

            return false;
        }

        // 掩体遮挡检测

        boolean clearLine(
            float x1,float y1,
            float x2,float y2){

            int steps=Math.max(
                1,
                (int)(dist(x1,y1,x2,y2)/6)
            );

            for(int i=0;i<=steps;i++){

                float t=i/(float)steps;

                float x=x1+(x2-x1)*t;
                float y=y1+(y2-y1)*t;

                for(RectF wall:walls){

                    if(wall.contains(x,y)){

                        return false;
                    }
                }
            }

            return true;
        }

        // 随机生成机器人

        void spawn(){

            for(int i=0;i<100;i++){

                float x=
                    40+random.nextFloat()*1200;

                float y=
                    40+random.nextFloat()*640;

                if(dist(x,y,px,py)>260 &&
                   !blocked(x,y,20)){

                    boolean overlap=false;

                    for(Enemy e:enemies){

                        if(dist(x,y,e.x,e.y)<45){

                            overlap=true;
                            break;
                        }
                    }

                    if(!overlap){

                        enemies.add(
                            new Enemy(x,y)
                        );

                        return;
                    }
                }
            }
        }

        // 创建粒子特效

        void burst(float x,float y,
                   int color,int count){

            for(int i=0;i<count;i++){

                if(particles.size()>=300){

                    break;
                }

                float angle=
                    random.nextFloat()*6.28318f;

                float speed=
                    30+random.nextFloat()*130;

                particles.add(
                    new Particle(
                        x,y,
                        (float)Math.cos(angle)*speed,
                        (float)Math.sin(angle)*speed,
                        color
                    )
                );
            }
        }

        // 自动换弹

        void autoReload(long now){

            if(weapon.type==3 ||
               reloading ||
               ammo>0){

                return;
            }

            reloading=true;

            reloadUntil=
                now+weapon.reloadTime;
        }

        // 射击系统

        void shoot(long now){

            if(reloading ||
               now-lastShot<weapon.interval){

                return;
            }

            boolean melee=weapon.type==3;

            if(!melee && ammo<=0){

                autoReload(now);

                return;
            }

            lastShot=now;

            if(!melee){

                ammo--;
            }

            float dx=aimX-px;
            float dy=aimY-py;

            float len=(float)Math.hypot(dx,dy);

            if(len<1){

                dx=1;
                dy=0;
                len=1;
            }

            dx/=len;
            dy/=len;

            // 计算虚拟弹道终点

            float nearest=weapon.range;

            for(float d=5;d<nearest;d+=5){

                float sx=px+dx*d;
                float sy=py+dy*d;

                if(blocked(sx,sy,1)){

                    nearest=d;

                    break;
                }
            }

            Enemy hit=null;

            for(Enemy e:enemies){

                float ex=e.x-px;
                float ey=e.y-py;

                float along=ex*dx+ey*dy;

                float side=Math.abs(
                    ex*dy-ey*dx
                );

                if(along>0 &&
                   along<nearest &&
                   side<(melee?45:24) &&
                   dist(px,py,e.x,e.y)
                       <=weapon.range &&
                   clearLine(px,py,e.x,e.y)){

                    hit=e;

                    nearest=along;
                }
            }

            shotX=px+dx*nearest;
            shotY=py+dy*nearest;

            // 命中机器人

            if(hit!=null){

                hit.hp-=weapon.damage;

                burst(
                    hit.x,
                    hit.y,
                    0xFFFFB040,
                    8
                );

                if(hit.hp<=0){

                    burst(
                        hit.x,
                        hit.y,
                        0xFFFF7040,
                        20
                    );

                    enemies.remove(hit);

                    kills++;

                    spawn();
                }
            }

            // 枪口闪光

            if(!melee){

                burst(
                    px+dx*45,
                    py+dy*45,
                    0xFFFFD76A,
                    6
                );
            }

            flashUntil=now+70;

            // 最后一发子弹射出后立即换弹

            if(!melee && ammo<=0){

                autoReload(now);
            }
        }

        // 游戏状态更新

        void update(long now,float dt){

            if(!active || paused){

                return;
            }

            // 玩家移动

            float nx=px+joyX*250*dt;
            float ny=py+joyY*250*dt;

            if(!blocked(nx,py,20)){

                px=nx;
            }

            if(!blocked(px,ny,20)){

                py=ny;
            }

            // 自动完成换弹

            if(reloading && now>=reloadUntil){

                ammo=weapon.magazine;

                reloading=false;
            }

            // 持续射击

            if(firing){

                shoot(now);
            }

            // 机器人AI

            for(Enemy e:enemies){

                float d=dist(
                    e.x,e.y,px,py
                );

                if(d>40){

                    float speed=
                        75+Math.min(mode,2)*25;

                    float dx=
                        (px-e.x)/d*speed*dt;

                    float dy=
                        (py-e.y)/d*speed*dt;

                    if(!blocked(
                        e.x+dx,e.y,17
                    )){

                        e.x+=dx;
                    }

                    if(!blocked(
                        e.x,e.y+dy,17
                    )){

                        e.y+=dy;
                    }
                }

                // 训练场不会受到伤害

                if(mode!=3 &&
                   d<160 &&
                   clearLine(
                       e.x,e.y,px,py
                   ) &&
                   now-e.attack>850){

                    e.attack=now;

                    hp-=3+mode*2;

                    burst(
                        px,py,
                        0xFFFF5050,
                        5
                    );
                }
            }

            // 更新粒子动画

            Iterator<Particle> iterator=
                particles.iterator();

            while(iterator.hasNext()){

                Particle a=iterator.next();

                a.x+=a.vx*dt;
                a.y+=a.vy*dt;

                a.life-=dt;

                if(a.life<=0){

                    iterator.remove();
                }
            }

            // 保持机器人数量

            if(enemies.size()<
               5+Math.min(mode,2)){

                spawn();
            }

            // 判断竞技胜负

            if(kills>=targetKills){

                finishMatch(true);

            }else if(hp<=0){

                finishMatch(false);

            }else if(
                mode!=3 &&
                now-startTime>=180000
            ){

                finishMatch(false);
            }
        }

        // PART 3 END

        // PART 4 START

        // 人物模型绘制

        void drawSoldier(
            Canvas c,
            float x,float y,
            float angle,
            boolean player
        ){

            c.save();
            c.translate(x,y);
            c.rotate(angle);

            int armor=player
                ?0xFF286A91
                :0xFF963E42;

            int light=player
                ?0xFF55DFFF
                :0xFFFF6565;

            p.setColor(0x55000000);

            c.drawOval(
                new RectF(-23,-17,24,23),p
            );

            // 双腿

            box(c,p,-21,-14,-7,-4,
                0xFF202A38);

            box(c,p,-21,4,-7,14,
                0xFF202A38);

            // 身体装甲

            box(c,p,-13,-15,13,15,armor);

            box(c,p,-10,-10,10,10,
                0xFF354659);

            // 肩部

            box(c,p,-9,-23,8,-13,armor);

            box(c,p,-9,13,8,23,armor);

            // 手臂

            box(c,p,5,-20,25,-12,
                0xFF354659);

            box(c,p,5,12,25,20,
                0xFF354659);

            // 头盔

            p.setColor(0xFF17212E);

            c.drawCircle(6,0,11,p);

            p.setColor(armor);

            c.drawCircle(7,0,9,p);

            // 面罩

            box(c,p,10,-7,16,7,light);

            box(c,p,-12,-6,-8,6,light);

            // 绘制当前装备

            if(player){

                drawWeapon(
                    c,p,weapon,
                    20,0,
                    0.42f,0
                );

            }else{

                box(c,p,19,-5,36,5,
                    0xFF202832);

                box(c,p,34,-2,44,2,
                    0xFF68788A);

                box(c,p,21,-4,29,-2,
                    light);
            }

            c.restore();
        }

        // 文字绘制

        void text(
            Canvas c,String s,
            float x,float y,
            float size,int color
        ){

            p.setColor(color);
            p.setTextSize(size);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.LEFT);

            c.drawText(s,x,y,p);
        }

        // 地图绘制

        void drawMap(Canvas c){

            c.drawColor(0xFF1B2937);

            p.setColor(0xFF263849);
            p.setStrokeWidth(1);

            for(int x=0;x<1280;x+=40){

                c.drawLine(x,0,x,720,p);
            }

            for(int y=0;y<720;y+=40){

                c.drawLine(0,y,1280,y,p);
            }

            p.setColor(0xFF354A5E);
            p.setStrokeWidth(4);

            c.drawLine(640,0,640,720,p);

            p.setStyle(Paint.Style.STROKE);

            c.drawCircle(640,360,100,p);

            p.setStyle(Paint.Style.FILL);

            for(RectF wall:walls){

                p.setColor(0x66000000);

                c.drawRoundRect(
                    new RectF(
                        wall.left+8,
                        wall.top+8,
                        wall.right+8,
                        wall.bottom+8
                    ),
                    5,5,p
                );

                p.setColor(0xFF45566A);

                c.drawRoundRect(
                    wall,5,5,p
                );

                box(c,p,
                    wall.left+5,
                    wall.top+5,
                    wall.right-5,
                    wall.top+12,
                    0xFF71869A
                );

                for(float x=wall.left+12;
                    x<wall.right-8;x+=16){

                    box(c,p,
                        x,wall.top+17,
                        x+5,wall.bottom-8,
                        0xFF344354
                    );
                }

                box(c,p,
                    wall.left,
                    wall.bottom-5,
                    wall.right,
                    wall.bottom,
                    0xFFD2A844
                );
            }
        }

        // 游戏画面

        @Override
        protected void onDraw(Canvas c){

            super.onDraw(c);

            long now=
                SystemClock.elapsedRealtime();

            float dt=lastFrame==0
                ?0
                :Math.min(
                    0.05f,
                    (now-lastFrame)/1000f
                );

            lastFrame=now;

            update(now,dt);

            c.save();

            c.scale(
                getWidth()/1280f,
                getHeight()/720f
            );

            drawMap(c);

            // 绘制敌人

            for(Enemy e:enemies){

                float angle=
                    (float)Math.toDegrees(
                        Math.atan2(
                            py-e.y,
                            px-e.x
                        )
                    );

                drawSoldier(
                    c,e.x,e.y,
                    angle,false
                );

                box(c,p,
                    e.x-24,e.y-34,
                    e.x+24,e.y-28,
                    0xFF111822
                );

                box(c,p,
                    e.x-24,e.y-34,
                    e.x-24+
                    48*Math.max(0,e.hp)/100f,
                    e.y-28,
                    0xFF45D977
                );
            }

            float angle=
                (float)Math.toDegrees(
                    Math.atan2(
                        aimY-py,
                        aimX-px
                    )
                );

            drawSoldier(
                c,px,py,angle,true
            );

            // 射击与近战特效

            if(now<flashUntil){

                if(weapon.type!=3){

                    p.setColor(0x55FFD76A);
                    p.setStrokeWidth(9);

                    c.drawLine(
                        px,py,shotX,shotY,p
                    );

                    p.setColor(
                        COLORS[weapon.grade]
                    );

                    p.setStrokeWidth(3);

                    c.drawLine(
                        px,py,shotX,shotY,p
                    );

                }else{

                    p.setColor(0xAA66DDFF);

                    p.setStyle(
                        Paint.Style.STROKE
                    );

                    p.setStrokeWidth(8);

                    c.drawArc(
                        new RectF(
                            px-65,py-65,
                            px+65,py+65
                        ),
                        angle-45,90,false,p
                    );

                    p.setStyle(
                        Paint.Style.FILL
                    );
                }
            }

            // 粒子动画

            for(Particle a:particles){

                int alpha=Math.max(
                    0,
                    Math.min(
                        255,
                        (int)(
                            a.life/0.35f*255
                        )
                    )
                );

                p.setColor(a.color);
                p.setAlpha(alpha);

                c.drawCircle(
                    a.x,a.y,3,p
                );
            }

            p.setAlpha(255);

            // 准星

            p.setColor(Color.WHITE);
            p.setStrokeWidth(2);

            c.drawLine(
                aimX-12,aimY,
                aimX+12,aimY,p
            );

            c.drawLine(
                aimX,aimY-12,
                aimX,aimY+12,p
            );

            // 顶部状态栏

            box(c,p,
                12,10,1135,90,
                0xDD101827
            );

            text(c,
                "生命 "+Math.max(0,hp),
                28,38,24,
                0xFF49E687
            );

            box(c,p,
                28,49,205,63,
                0xFF354050
            );

            box(c,p,
                28,49,
                28+177*Math.max(0,hp)/100f,
                63,
                0xFF49E687
            );

            text(c,
                "击败 "+kills+
                (mode==3
                    ?""
                    :"/"+targetKills),
                250,38,24,
                Color.WHITE
            );

            text(c,
                weapon.type==3
                    ?"近战武器"
                    :"弹药 "+ammo+
                     "/"+weapon.magazine,
                480,38,24,
                Color.YELLOW
            );

            text(c,
                RANKS[rank()],
                790,38,24,CYAN
            );

            text(c,
                weapon.name,
                250,72,23,
                COLORS[weapon.grade]
            );

            // 倒计时

            if(mode!=3){

                long seconds=Math.max(
                    0,
                    180-(now-startTime)/1000
                );

                text(c,
                    "剩余 "+seconds+"秒",
                    900,72,23,
                    Color.WHITE
                );
            }

            // 自动换弹进度条

            if(reloading){

                float progress=1-
                    (reloadUntil-now)/
                    (float)weapon.reloadTime;

                progress=Math.max(
                    0,Math.min(1,progress)
                );

                box(c,p,
                    480,110,800,154,
                    0xDD101827
                );

                text(c,
                    "自动换弹中...",
                    555,132,20,
                    Color.WHITE
                );

                box(c,p,
                    495,140,785,148,
                    0xFF344354
                );

                box(c,p,
                    495,140,
                    495+290*progress,148,
                    CYAN
                );
            }

            // 移动摇杆

            p.setColor(0x5549DFFF);

            c.drawCircle(130,580,83,p);

            p.setColor(0xAA49DFFF);

            c.drawCircle(
                130+joyX*55,
                580+joyY*55,
                31,p
            );

            text(c,
                "移动",
                105,690,23,
                Color.WHITE
            );

            // 射击按钮

            p.setColor(0xAAE34A4A);

            c.drawCircle(
                1140,580,70,p
            );

            p.setColor(0xFFFFA0A0);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);

            c.drawCircle(
                1140,580,56,p
            );

            p.setStyle(Paint.Style.FILL);

            text(c,
                weapon.type==3
                    ?"攻击"
                    :"射击",
                1115,590,25,
                Color.WHITE
            );

            // 退出按钮

            box(c,p,
                1150,10,1265,65,
                0xFF344354
            );

            text(c,
                "退出",
                1175,46,25,
                Color.WHITE
            );

            c.restore();

            if(active && !paused){

                postInvalidateOnAnimation();
            }
        }

        // 移动摇杆控制

        void joystick(float x,float y){

            float dx=x-130;
            float dy=y-580;

            float length=Math.max(
                55,
                (float)Math.hypot(dx,dy)
            );

            joyX=dx/length;
            joyY=dy/length;
        }

        // 多点触控

        @Override
        public boolean onTouchEvent(
            MotionEvent e
        ){

            if(!active || paused){

                return true;
            }

            int action=e.getActionMasked();
            int index=e.getActionIndex();

            float sx=1280f/
                Math.max(1,getWidth());

            float sy=720f/
                Math.max(1,getHeight());

            if(
                action==MotionEvent.ACTION_DOWN ||
                action==MotionEvent.ACTION_POINTER_DOWN
            ){

                float x=e.getX(index)*sx;
                float y=e.getY(index)*sy;

                int id=e.getPointerId(index);

                if(x>1150 && y<65){

                    active=false;

                    showMenu();

                    return true;
                }

                if(
                    x<300 &&
                    y>430 &&
                    movePointer==-1
                ){

                    movePointer=id;

                    joystick(x,y);

                }else if(aimPointer==-1){

                    aimPointer=id;

                    if(dist(
                        x,y,1140,580
                    )>75){

                        aimX=x;
                        aimY=y;
                    }

                    firing=true;
                }

            }else if(
                action==MotionEvent.ACTION_MOVE
            ){

                for(int i=0;
                    i<e.getPointerCount();i++){

                    int id=e.getPointerId(i);

                    float x=e.getX(i)*sx;
                    float y=e.getY(i)*sy;

                    if(id==movePointer){

                        joystick(x,y);

                    }else if(
                        id==aimPointer &&
                        dist(x,y,1140,580)>75
                    ){

                        aimX=x;
                        aimY=y;
                    }
                }

            }else if(
                action==MotionEvent.ACTION_UP ||
                action==MotionEvent.ACTION_POINTER_UP
            ){

                int id=e.getPointerId(index);

                if(id==movePointer){

                    movePointer=-1;
                    joyX=0;
                    joyY=0;
                }

                if(id==aimPointer){

                    aimPointer=-1;
                    firing=false;
                }

            }else if(
                action==MotionEvent.ACTION_CANCEL
            ){

                resetTouch();
            }

            return true;
        }

        // 重置触控状态

        void resetTouch(){

            movePointer=-1;
            aimPointer=-1;

            joyX=0;
            joyY=0;

            firing=false;
        }

        // 暂停游戏

        void pauseGame(){

            if(!paused){

                paused=true;

                pauseTime=
                    SystemClock.elapsedRealtime();

                resetTouch();
            }
        }

        // 恢复游戏

        void resumeGame(){

            if(paused){

                long now=
                    SystemClock.elapsedRealtime();

                long gap=now-pauseTime;

                startTime+=gap;
                lastShot+=gap;
                reloadUntil+=gap;
                flashUntil+=gap;

                for(Enemy e:enemies){

                    e.attack+=gap;
                }

                lastFrame=0;

                paused=false;

                invalidate();
            }
        }

        // 胜负结算与段位晋升

        void finishMatch(boolean win){

            if(!active){

                return;
            }

            active=false;

            resetTouch();

            int oldRank=rank();
            int reward=0;

            if(mode!=3){

                reward=win
                    ?35+mode*15
                    :-10;

                points=Math.max(
                    0,points+reward
                );

                if(
                    weapons.get(equipped).grade
                    >rank()
                ){

                    equipped=0;
                }

                saveGame();
            }

            String promotion=
                rank()>oldRank
                ?"\n恭喜晋升："+RANKS[rank()]
                :"";

            final String result=
                "击败敌人："+kills+
                "\n积分变化："+reward+
                "\n当前积分："+points+
                "\n当前段位："+RANKS[rank()]+
                promotion;

            post(()->{

                if(
                    isFinishing() ||
                    game!=this
                ){

                    return;
                }

                new AlertDialog.Builder(
                    MainActivity.this
                )
                .setTitle(
                    win
                    ?"竞技胜利"
                    :"竞技失败"
                )
                .setMessage(result)
                .setCancelable(false)
                .setPositiveButton(
                    "返回大厅",
                    (d,n)->showMenu()
                )
                .show();
            });
        }

    }

    // 安卓返回键

    @Override
    public void onBackPressed(){

        showMenu();
    }

    // 应用进入后台

    @Override
    protected void onPause(){

        super.onPause();

        if(game!=null){

            game.pauseGame();
        }
    }

    // 应用返回前台

    @Override
    protected void onResume(){

        super.onResume();

        immersive();

        if(game!=null){

            game.resumeGame();
        }
    }

    // 应用关闭

    @Override
    protected void onDestroy(){

        if(game!=null){

            game.active=false;
        }

        super.onDestroy();
    }

}
// PART 4 END - QZKING COMPLETE

        
