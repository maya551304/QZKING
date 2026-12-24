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

    // ===================================
    // 武器数据
    // ===================================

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

    // ===================================
    // 武器美术绘制引擎
    // ===================================

    void box(
        Canvas c,
        Paint p,
        float l,
        float t,
        float r,
        float b,
        int color
    ) {

        p.setColor(color);
        p.setStyle(Paint.Style.FILL);

        c.drawRoundRect(
            new RectF(l,t,r,b),
            3,3,p
        );
    }

    void polygon(
        Canvas c,
        Paint p,
        int color,
        float... xy
    ) {

        Path path = new Path();

        path.moveTo(xy[0], xy[1]);

        for (int i = 2; i < xy.length; i += 2) {
            path.lineTo(xy[i], xy[i+1]);
        }

        path.close();

        p.setStyle(Paint.Style.FILL);
        p.setColor(color);

        c.drawPath(path,p);
    }

    void drawWeapon(
        Canvas c,
        Paint p,
        Weapon w,
        float x,
        float y,
        float scale,
        float angle
    ) {

        c.save();

        c.translate(x,y);
        c.rotate(angle);
        c.scale(scale,scale);

        int accent = COLORS[w.grade];

        int metal = 0xFF414D5D;
        int dark = 0xFF151D28;
        int light = 0xFF8192A5;

        float variant = w.style;

        if (w.grade == 0) {
            metal = 0xFF665A50;
        }

        if (w.grade >= 5) {
            metal = 0xFF38475C;
        }

        // 高等级动态能量

        if (w.grade >= 5) {

            int alpha = 45 + (int)(
                35 * (
                    1 + Math.sin(
                        SystemClock.elapsedRealtime()/180.0
                    )
                )
            );

            p.setColor(
                Color.argb(
                    alpha,
                    Color.red(accent),
                    Color.green(accent),
                    Color.blue(accent)
                )
            );

            c.drawOval(
                new RectF(-48,-24,115,28),
                p
            );
        }

        switch (w.type) {

            // 狙击枪

            case 0:

                polygon(
                    c,p,metal,
                    -45,-9,
                    -16,-12,
                    -8,8,
                    -38,12,
                    -45,5
                );

                box(c,p,-18,-11,43,11,metal);

                box(
                    c,p,40,-5,
                    95+variant*2,5,
                    dark
                );

                box(
                    c,p,92+variant*2,-9,
                    108+variant*2,9,
                    light
                );

                box(c,p,-8,-23,30,-15,dark);

                box(c,p,-13,-26,-5,-12,light);

                box(c,p,28,-26,37,-12,light);

                polygon(
                    c,p,dark,
                    0,8,15,8,10,29,-2,26
                );

                box(c,p,19,9,30,23,metal);

                box(c,p,-12,-8,38,-5,accent);

                if (w.style % 2 == 0) {

                    polygon(
                        c,p,accent,
                        38,-13,58,-8,
                        43,3,31,0
                    );
                }

                break;

            // 突击步枪

            case 1:

                polygon(
                    c,p,dark,
                    -40,-9,-13,-11,
                    -5,10,-35,13
                );

                box(c,p,-15,-13,40,12,metal);

                box(
                    c,p,38,-7,
                    65+variant*2,7,
                    dark
                );

                box(
                    c,p,64+variant*2,-10,
                    76+variant*2,10,
                    light
                );

                polygon(
                    c,p,metal,
                    8,9,25,9,
                    32,31,18,34
                );

                polygon(
                    c,p,dark,
                    -6,9,5,9,
                    0,28,-12,26
                );

                box(c,p,2,-20,23,-14,dark);

                box(c,p,-10,-9,37,-5,accent);

                for (int i = 0; i < 3; i++) {

                    box(
                        c,p,
                        26+i*6,-2,
                        29+i*6,5,
                        light
                    );
                }

                break;

            // 手枪

            case 2:

                box(
                    c,p,-12,-12,
                    32+variant*2,4,
                    metal
                );

                box(
                    c,p,-10,-7,
                    28+variant*2,-4,
                    accent
                );

                polygon(
                    c,p,dark,
                    -10,3,9,3,
                    3,29,-13,29
                );

                box(
                    c,p,25+variant*2,-8,
                    39+variant*2,0,
                    light
                );

                for (int i = 0; i < 4; i++) {

                    box(
                        c,p,
                        -7+i*3,-11,
                        -6+i*3,-5,
                        dark
                    );
                }

                break;

            // 刀具

            case 3:

                box(c,p,-35,-7,-5,7,dark);

                box(c,p,-8,-15,0,15,accent);

                polygon(
                    c,p,light,
                    0,-10,
                    35+variant*3,-15,
                    67+variant*3,0,
                    30+variant*3,11,
                    0,8
                );

                polygon(
                    c,p,accent,
                    0,-4,
                    35+variant*3,-8,
                    67+variant*3,0,
                    25,4
                );

                for (int i = 0; i < 5; i++) {

                    box(
                        c,p,
                        -32+i*5,-6,
                        -30+i*5,6,
                        metal
                    );
                }

                break;
        }

        // 每把武器的独立装饰

        Random detail = new Random(w.id * 973L);

        for (int i = 0; i < 5; i++) {

            float dx = detail.nextInt(24);
            float dy = detail.nextInt(8)-4;

            p.setColor(accent);

            c.drawCircle(
                dx,dy,
                0.8f+detail.nextFloat(),
                p
            );
        }

        if (w.grade == 6) {

            polygon(
                c,p,0xFFFFD76A,
                4,-14,
                10,-22,
                16,-14,
                10,-7
            );
        }

        c.restore();
    }

    // ===================================
    // 主菜单
    // ===================================

    LinearLayout page() {

        LinearLayout root = new LinearLayout(this);

        root.setOrientation(
            LinearLayout.VERTICAL
        );

        root.setPadding(20,12,20,12);
        root.setBackgroundColor(BG);

        return root;
    }

    TextView label(
        String value,
        int size,
        int color
    ) {

        TextView t = new TextView(this);

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(5,5,5,5);

        return t;
    }

    void button(
        LinearLayout root,
        String value,
        Runnable action
    ) {

        Button b = new Button(this);

        b.setText(value);
        b.setTextColor(Color.WHITE);

        b.setBackgroundTintList(
            android.content.res.ColorStateList
                .valueOf(PANEL)
        );

        b.setOnClickListener(
            v -> action.run()
        );

        root.addView(b);
    }

    void showMenu() {

        if (game != null) {
            game.active = false;
            game = null;
        }

        LinearLayout root = page();

        root.addView(
            label("QZKING",36,CYAN)
        );

        root.addView(
            label(
                "竞技射击 · V2.0",
                15,Color.WHITE
            )
        );

        root.addView(
            label(
                RANKS[rank()] +
                "  |  积分 " + points,
                22,COLORS[rank()]
            )
        );

        LinearLayout content =
            new LinearLayout(this);

        content.setOrientation(
            LinearLayout.HORIZONTAL
        );

        LinearLayout left = page();
        LinearLayout right = page();

        content.addView(
            left,
            new LinearLayout.LayoutParams(
                0,-1,1
            )
        );

        content.addView(
            right,
            new LinearLayout.LayoutParams(
                0,-1,1
            )
        );

        button(
            left,
            "普通竞技 · 青铜—黄金",
            () -> startGame(0)
        );

        button(
            left,
            "中级竞技 · 黄金—钻石",
            () -> startGame(1)
        );

        button(
            left,
            "高级竞技 · 钻石—王者",
            () -> startGame(2)
        );

        button(
            left,
            "离线训练场",
            () -> startGame(3)
        );

        Weapon current = weapons.get(equipped);

        right.addView(
            label(
                current.name,
                18,COLORS[current.grade]
            )
        );

        right.addView(
            new WeaponPreview(this,current),
            new LinearLayout.LayoutParams(
                -1,0,1
            )
        );

        button(
            right,
            "武器仓库 · 200种",
            this::showWeapons
        );

        button(
            right,
            "段位晋升说明",
            this::showRanks
        );

        root.addView(
            content,
            new LinearLayout.LayoutParams(
                -1,0,1
            )
        );

        setContentView(root);

        immersive();
    }

    void showRanks() {

        StringBuilder s = new StringBuilder();

        for (int i = 0; i < 7; i++) {

            s.append(RANKS[i])
                .append("：")
                .append(i*100)
                .append("积分，解锁")
                .append(GRADES[i])
                .append("级武器\n");
        }

        new AlertDialog.Builder(this)
            .setTitle("自动段位晋升")
            .setMessage(s.toString())
            .setPositiveButton("确定",null)
            .show();
    }

    // ===================================
    // 武器预览
    // ===================================

    class WeaponPreview extends View {

        Paint paint = new Paint(
            Paint.ANTI_ALIAS_FLAG
