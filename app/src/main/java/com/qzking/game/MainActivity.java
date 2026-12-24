package com.qzking.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.widget.*;

import java.util.*;

public class MainActivity extends Activity {

    static final String[] RANKS = {
        "青铜", "白银", "黄金", "白金",
        "钻石", "星射", "王者"
    };

    static final String[] GRADES = {
        "Z", "F", "E", "D", "C", "B", "A"
    };

    static final int[] GRADE_COLORS = {
        Color.GRAY,
        Color.WHITE,
        Color.GREEN,
        Color.CYAN,
        Color.MAGENTA,
        Color.YELLOW,
        Color.RED
    };

    ArrayList<Weapon> weapons = new ArrayList<>();

    SharedPreferences save;

    int points = 0;
    int equipped = 0;

    GameView gameView;

    @Override
    public void onCreate(Bundle state) {

        super.onCreate(state);

        getWindow().addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        );

        getWindow().getDecorView()
            .setSystemUiVisibility(
                5894 | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );

        save = getSharedPreferences(
            "QZKING_SAVE",
            MODE_PRIVATE
        );

        points = Math.max(
            0,
            save.getInt("points", 0)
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

    int rank() {

        return Math.min(
            6,
            points / 100
        );
    }

    void saveGame() {

        save.edit()
            .putInt("points", points)
            .putInt("equipped", equipped)
            .apply();
    }

    class Weapon {

        int id;
        String name;
        String type;

        int grade;
        int damage;
        int magazine;
        int interval;

        float range;

        Weapon(
            int id,
            String name,
            String type,
            int grade
        ) {

            this.id = id;
            this.name = name;
            this.type = type;
            this.grade = grade;

            switch (type) {

                case "狙击枪":

                    damage = 55 + grade * 5;
                    magazine = 5;
                    interval = 750;
                    range = 1100;
                    break;

                case "突击步枪":

                    damage = 20 + grade * 3;
                    magazine = 30;
                    interval = 130;
                    range = 650;
                    break;

                case "手枪":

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
        }
    }

    void addWeapons(
        String prefix,
        String type,
        String names,
        int[] distribution
    ) {

        String[] list = names.split(",");

        int index = 0;

        for (int g = 0; g < 7; g++) {

            for (
                int j = 0;
                j < distribution[g];
                j++
            ) {

                if (index >= list.length) {
                    return;
                }

                weapons.add(
                    new Weapon(
                        weapons.size() + 1,
                        prefix + "-" +
                        String.format(
                            Locale.US,
                            "%02d",
                            index + 1
                        ) +
                        " " + list[index],
                        type,
                        g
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
            "S",
            "狙击枪",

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
            "AR",
            "突击步枪",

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
            "P",
            "手枪",

            "小铁拳,灰影,黑蛇,赤蝎," +
            "银蛇,沙鹰,夜狐," +
            "冰刺,雷鸣,黑鹰," +
            "火凤凰,银色裁决,幽灵之牙,赤龙之息," +
            "黄金之鹰,雷神之怒,暗夜审判,星辰之光," +
            "神罚,王者裁决",

            new int[]{2,2,3,3,4,4,2}
        );

        // 30种近战刀具

        addWeapons(
            "K",
            "刀具",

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

    // ==========================
    // 主菜单
    // ==========================

    LinearLayout createPage() {

        LinearLayout root = new LinearLayout(this);

        root.setOrientation(LinearLayout.VERTICAL);

        root.setPadding(24, 16, 24, 16);

        root.setGravity(Gravity.CENTER_HORIZONTAL);

        root.setBackgroundColor(
            Color.rgb(15, 23, 42)
        );

        return root;
    }

    TextView text(
        String value,
        int size,
        int color
    ) {

        TextView t = new TextView(this);

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);

        return t;
    }

    void button(
        LinearLayout root,
        String name,
        Runnable action
    ) {

        Button b = new Button(this);

        b.setText(name);

        b.setOnClickListener(v -> action.run());

        root.addView(
            b,
            new LinearLayout.LayoutParams(
                -1,
                -2
            )
        );
    }

    void showMenu() {

        if (gameView != null) {

            gameView.active = false;
            gameView = null;
        }

        ScrollView scroll = new ScrollView(this);

        LinearLayout root = createPage();

        root.addView(
            text("QZKING", 40, Color.YELLOW)
        );

        root.addView(
            text(
                "竞技射击 · V1.0",
                18,
                Color.WHITE
            )
        );

        root.addView(
            text(
                "当前段位：" + RANKS[rank()] +
                "    积分：" + points,
                22,
                Color.CYAN
            )
        );

        root.addView(
            text(
                "当前武器：" +
                weapons.get(equipped).name,
                18,
                Color.WHITE
            )
        );

        button(
            root,
            "普通竞技（青铜—黄金）",
            () -> startGame(0)
        );

        button(
            root,
            "中级竞技（黄金—钻石）",
            () -> startGame(1)
        );

        button(
            root,
            "高级竞技（钻石—王者）",
            () -> startGame(2)
        );

        button(
            root,
            "训练场",
            () -> startGame(3)
        );

        button(
            root,
            "武器仓库（" + weapons.size() + "种）",
            this::showWeapons
        );

        button(
            root,
            "段位说明",
            this::showRanks
        );

        scroll.addView(root);

        setContentView(scroll);
    }

    void showRanks() {

        StringBuilder s = new StringBuilder();

        for (int i = 0; i < 7; i++) {

            s.append(RANKS[i])
                .append("：")
                .append(i * 100)
                .append("积分")
                .append("，解锁")
                .append(GRADES[i])
                .append("级武器\n");
        }

        new AlertDialog.Builder(this)
            .setTitle("段位与武器解锁")
            .setMessage(s.toString())
            .setPositiveButton("确定", null)
            .show();
    }

    // ==========================
    // 武器仓库
    // ==========================

    void showWeapons() {

        LinearLayout root = createPage();

        root.addView(
            text(
                "武器仓库 · 200种武器",
                25,
                Color.YELLOW
            )
        );

        Spinner filter = new Spinner(this);

        String[] types = {
            "全部武器",
            "狙击枪",
            "突击步枪",
            "手枪",
            "刀具"
        };

        ArrayAdapter<String> adapter =
            new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                types
            );

        filter.setAdapter(adapter);

        root.addView(filter);

        ScrollView scroll = new ScrollView(this);

        LinearLayout list = new LinearLayout(this);

        list.setOrientation(
            LinearLayout.VERTICAL
        );

        scroll.addView(list);

        root.addView(
            scroll,
            new LinearLayout.LayoutParams(
                -1,
                0,
                1
            )
        );

        filter.setOnItemSelectedListener(
            new AdapterView.OnItemSelectedListener() {

                @Override
                public void onNothingSelected(
                    AdapterView<?> parent
                ) {}

                @Override
                public void onItemSelected(
                    AdapterView<?> parent,
                    View view,
                    int position,
                    long id
                ) {

                    list.removeAllViews();

                    for (
                        int i = 0;
                        i < weapons.size();
                        i++
                    ) {

                        Weapon w = weapons.get(i);

                        if (
                            position != 0 &&
                            !w.type.equals(types[position])
                        ) {
                            continue;
                        }

                        final int index = i;

                        Button b = new Button(
                            MainActivity.this
                        );

                        boolean unlocked =
                            w.grade <= rank();

                        b.setText(
                            "[" + GRADES[w.grade] + "] " +
                            w.name +
                            " | " + w.type +
                            " | " +
                            (
                                equipped == i
                                ? "已装备"
                                : unlocked
                                ? "可装备"
                                : "未解锁"
                            )
                        );

                        b.setBackgroundTintList(
                            android.content.res.ColorStateList
                                .valueOf(
                                    Color.rgb(38, 49, 68)
                                )
                        );

                        b.setTextColor(
                            GRADE_COLORS[w.grade]
                        );

                        b.setOnClickListener(
                            v -> weaponDetails(index)
                        );

                        list.addView(b);
                    }
                }
            }
        );

        button(root, "返回大厅", this::showMenu);

        setContentView(root);
    }

    void weaponDetails(int index) {

        Weapon w = weapons.get(index);

        AlertDialog.Builder dialog =
            new AlertDialog.Builder(this);

        dialog.setTitle(w.name);

        dialog.setMessage(
            "武器类型：" + w.type +
            "\n武器等级：" + GRADES[w.grade] +
            "\n游戏伤害：" + w.damage +
            "\n弹匣容量：" + w.magazine +
            "\n解锁段位：" + RANKS[w.grade]
        );

        if (w.grade <= rank()) {

            dialog.setPositiveButton(
                "装备武器",
                (d, n) -> {

                    equipped = index;

                    saveGame();

                    showWeapons();
                }
            );
        }

        dialog.setNegativeButton(
            "关闭",
            null
        );

        dialog.show();
    }

    // ==========================
    // 竞技模式
    // ==========================

    void startGame(int mode) {

        int r = rank();

        boolean allowed =
            mode == 3 ||
            (mode == 0 && r <= 2) ||
            (mode == 1 && r >= 2 && r <= 4) ||
            (mode == 2 && r >= 4);

        if (!allowed) {

            new AlertDialog.Builder(this)
                .setTitle("段位限制")
                .setMessage(
                    "当前段位不符合该竞技模式要求。"
                )
                .setPositiveButton("确定", null)
                .show();

            return;
        }

        gameView = new GameView(this, mode);

        setContentView(gameView);
    }

    // ==========================
    // 敌人数据
    // ==========================

    class Enemy {

        float x;
        float y;

        int hp = 100;

        long lastAttack = 0;

        Enemy(float x, float y) {

            this.x = x;
            this.y = y;
        }
    }

    // ==========================
    // 游戏战斗引擎
    // ==========================

    class GameView extends View {

        Paint p = new Paint(
            Paint.ANTI_ALIAS_FLAG
        );

        Random random = new Random();

        ArrayList<Enemy> enemies =
            new ArrayList<>();

        ArrayList<RectF> walls =
            new ArrayList<>();

        Weapon weapon;

        int mode;

        float worldW = 1280;
        float worldH = 720;

        float px = 640;
        float py = 360;

        float aimX = 900;
        float aimY = 360;

        float joyX = 0;
        float joyY = 0;

        float playerSpeed = 250;

        int hp = 100;
        int kills = 0;
        int ammo;

        int movePointer = -1;
        int aimPointer = -1;

        boolean firing = false;
        boolean reloading = false;
        boolean active = true;

        long reloadUntil = 0;
        long lastShot = 0;
        long lastFrame = 0;
        long flashUntil = 0;

        float shotX;
        float shotY;

        long startTime;

        int targetKills;

        GameView(
            Context context,
            int mode
        ) {

            super(context);

            this.mode = mode;

            weapon = weapons.get(equipped);

            ammo = weapon.magazine;

            targetKills = mode == 3
                ? 9999
                : 10 + mode * 5;

            startTime =
                android.os.SystemClock.elapsedRealtime();

            setFocusable(true);

            createMap();

            for (
                int i = 0;
                i < 5 + Math.min(mode, 2);
                i++
            ) {
                spawnEnemy();
            }
        }

        void createMap() {

            walls.add(
                new RectF(220, 160, 370, 220)
            );

            walls.add(
                new RectF(900, 160, 1050, 220)
            );

            walls.add(
                new RectF(220, 490, 370, 550)
            );

            walls.add(
                new RectF(900, 490, 1050, 550)
            );

            walls.add(
                new RectF(570, 80, 710, 145)
            );

            walls.add(
                new RectF(570, 575, 710, 640)
            );
        }

        void spawnEnemy() {

            for (int i = 0; i < 80; i++) {

                float x =
                    40 + random.nextFloat() * 1200;

                float y =
                    40 + random.nextFloat() * 640;

                if (
                    distance(x, y, px, py) > 260 &&
                    !blocked(x, y, 18)
                ) {

                    enemies.add(new Enemy(x, y));

                    return;
                }
            }
        }

        float distance(
            float x1,
            float y1,
            float x2,
            float y2
        ) {

            return (float)Math.hypot(
                x2 - x1,
                y2 - y1
            );
        }

        boolean blocked(
            float x,
            float y,
            float radius
        ) {

            if (
                x < radius ||
                x > worldW - radius ||
                y < radius ||
                y > worldH - radius
            ) {
                return true;
            }

            for (RectF wall : walls) {

                if (
                    x + radius > wall.left &&
                    x - radius < wall.right &&
                    y + radius > wall.top &&
                    y - radius < wall.bottom
                ) {
                    return true;
                }
            }

            return false;
        }

        boolean clearLine(
            float x1,
            float y1,
            float x2,
            float y2
        ) {

            float d = distance(
                x1, y1, x2, y2
            );

            int steps = Math.max(
                1,
                (int)(d / 8)
            );

            for (int i = 0; i <= steps; i++) {

                float t = i / (float)steps;

                float x = x1 + (x2 - x1) * t;
                float y = y1 + (y2 - y1) * t;

                for (RectF wall : walls) {

                    if (wall.contains(x, y)) {
                        return false;
                    }
                }
            }

            return true;
        }

        void reload(long now) {

            if (
                weapon.type.equals("刀具") ||
                reloading ||
                ammo == weapon.magazine
            ) {
                return;
            }

            reloading = true;

            reloadUntil = now + 1300;
        }

        void shoot(long now) {

            if (
                reloading ||
                now - lastShot < weapon.interval
            ) {
                return;
            }

            boolean melee =
                weapon.type.equals("刀具");

            if (!melee && ammo <= 0) {

                reload(now);

                return;
            }

            lastShot = now;

            if (!melee) {
                ammo--;
            }

            float dx = aimX - px;
            float dy = aimY - py;

            float len = (float)Math.hypot(dx, dy);

            if (len < 1) {
                dx = 1;
                dy = 0;
                len = 1;
            }

            dx /= len;
            dy /= len;

            Enemy hit = null;

            float nearest = weapon.range;

            for (Enemy e : enemies) {

                float ex = e.x - px;
                float ey = e.y - py;

                float along = ex * dx + ey * dy;

                float side = Math.abs(
                    ex * dy - ey * dx
                );

                if (
                    along > 0 &&
                    along < nearest &&
                    side < (melee ? 45 : 24) &&
                    distance(px, py, e.x, e.y)
                        <= weapon.range &&
                    clearLine(px, py, e.x, e.y)
                ) {

                    hit = e;
                    nearest = along;
                }
            }

            shotX = px + dx * nearest;
            shotY = py + dy * nearest;

            if (hit != null) {

                shotX = hit.x;
                shotY = hit.y;

                hit.hp -= weapon.damage;

                if (hit.hp <= 0) {

                    enemies.remove(hit);

                    kills++;

                    spawnEnemy();
                }
            }

            flashUntil = now + 65;
        }

        void update(long now, float dt) {

            if (!active) return;

            float nx =
                px + joyX * playerSpeed * dt;

            float ny =
                py + joyY * playerSpeed * dt;

            if (!blocked(nx, py, 18)) {
                px = nx;
            }

            if (!blocked(px, ny, 18)) {
                py = ny;
            }

            if (
                reloading &&
                now >= reloadUntil
            ) {

                ammo = weapon.magazine;

                reloading = false;
            }

            if (firing) {
                shoot(now);
            }

            for (Enemy e : enemies) {

                float d = distance(
                    e.x, e.y, px, py
                );

                if (d > 38) {

                    float speed =
                        75 + Math.min(mode, 2) * 25;

                    float dx =
                        (px - e.x) / d * speed * dt;

                    float dy =
                        (py - e.y) / d * speed * dt;

                    if (
                        !blocked(e.x + dx, e.y, 16)
                    ) {
                        e.x += dx;
                    }

                    if (
                        !blocked(e.x, e.y + dy, 16)
                    ) {
                        e.y += dy;
                    }
                }

                if (
                    mode != 3 &&
                    d < 160 &&
                    clearLine(e.x, e.y, px, py) &&
                    now - e.lastAttack > 850
                ) {

                    e.lastAttack = now;

                    hp -= 3 + mode * 2;
                }
            }

            if (kills >= targetKills) {

                finishMatch(true);

            } else if (hp <= 0) {

                finishMatch(false);

            } else if (
                mode != 3 &&
                now - startTime >= 180000
            ) {

                finishMatch(false);
            }
        }

        void finishMatch(boolean win) {

            if (!active) return;

            active = false;

            firing = false;

            int reward = 0;

            if (mode != 3) {

                reward = win
                    ? 35 + mode * 15
                    : -10;

                points = Math.max(
                    0,
                    points + reward
                );

                if (
                    weapons.get(equipped).grade > rank()
                ) {
                    equipped = 0;
                }

                saveGame();
            }

            final int resultReward = reward;

            post(() -> {

                if (
                    isFinishing() ||
                    gameView != this
                ) {
                    return;
                }

                new AlertDialog.Builder(
                    MainActivity.this
                )
                    .setTitle(
                        win ? "竞技胜利" : "竞技结束"
                    )
                    .setMessage(
                        "击败敌人：" + kills +
                        "\n积分变化：" + resultReward +
                        "\n当前积分：" + points +
                        "\n当前段位：" + RANKS[rank()]
                    )
                    .setCancelable(false)
                    .setPositiveButton(
                        "返回大厅",
                        (d, n) -> showMenu()
                    )
                    .setNegativeButton(
                        "再来一局",
                        (d, n) -> startGame(mode)
                    )
                    .show();
            });
        }

        // ==========================
        // 绘制游戏画面
        // ==========================

        void drawText(
            Canvas c,
            String value,
            float x,
            float y,
            float size,
            int color
        ) {

            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setTextSize(size);
            p.setTextAlign(Paint.Align.LEFT);

            c.drawText(value, x, y, p);
        }

        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            long now =
                android.os.SystemClock.elapsedRealtime();

            float dt = lastFrame == 0
                ? 0
                : Math.min(
                    0.05f,
                    (now - lastFrame) / 1000f
                );

            lastFrame = now;

            update(now, dt);

            canvas.save();

            canvas.scale(
                getWidth() / worldW,
                getHeight() / worldH
            );

            canvas.drawColor(
                Color.rgb(23, 32, 45)
            );

            // 地图网格

            p.setColor(
                Color.rgb(35, 47, 60)
            );

            p.setStrokeWidth(1);

            for (int x = 0; x < 1280; x += 40) {

                canvas.drawLine(
                    x, 0, x, 720, p
                );
            }

            for (int y = 0; y < 720; y += 40) {

                canvas.drawLine(
                    0, y, 1280, y, p
                );
            }

            // 障碍物

            for (RectF wall : walls) {

                p.setColor(
                    Color.rgb(85, 100, 120)
                );

                canvas.drawRoundRect(
                    wall, 8, 8, p
                );
            }

            // 敌方机器人

            for (Enemy e : enemies) {

                p.setColor(Color.RED);

                canvas.drawCircle(
                    e.x, e.y, 18, p
                );

                p.setColor(Color.DKGRAY);

                canvas.drawRect(
                    e.x - 22,
                    e.y - 30,
                    e.x + 22,
                    e.y - 25,
                    p
                );

                p.setColor(Color.GREEN);

                canvas.drawRect(
                    e.x - 22,
                    e.y - 30,
                    e.x - 22 + 44 *
                    Math.max(0, e.hp) / 100f,
                    e.y - 25,
                    p
                );
            }

            // 玩家

            p.setColor(Color.CYAN);

            canvas.drawCircle(
                px, py, 20, p
            );

            float angle = (float)Math.atan2(
                aimY - py,
                aimX - px
            );

            p.setColor(Color.WHITE);

            p.setStrokeWidth(8);

            canvas.drawLine(
                px,
                py,
                px + (float)Math.cos(angle) * 38,
                py + (float)Math.sin(angle) * 38,
                p
            );

            // 射击效果

            if (now < flashUntil) {

                p.setColor(Color.YELLOW);

                p.setStrokeWidth(4);

                canvas.drawLine(
                    px, py, shotX, shotY, p
                );
            }

            // 瞄准准星

            p.setColor(Color.WHITE);

            p.setStrokeWidth(2);

            canvas.drawLine(
                aimX - 12,
                aimY,
                aimX + 12,
                aimY,
                p
            );

            canvas.drawLine(
                aimX,
                aimY - 12,
                aimX,
                aimY + 12,
                p
            );

            // 顶部状态栏

            drawText(
                canvas,
                "HP " + Math.max(0, hp),
                25, 38, 26,
                Color.GREEN
            );

            drawText(
                canvas,
                "击败 " + kills +
                (
                    mode == 3
                    ? ""
                    : "/" + targetKills
                ),
                240, 38, 26,
                Color.WHITE
            );

            drawText(
                canvas,
                "弹药 " + ammo +
                "/" + weapon.magazine,
                480, 38, 26,
                Color.YELLOW
            );

            drawText(
                canvas,
                RANKS[rank()],
                770, 38, 26,
                Color.CYAN
            );

            drawText(
                canvas,
                weapon.name,
                25, 75, 23,
                GRADE_COLORS[weapon.grade]
            );

            if (mode != 3) {

                long seconds = Math.max(
                    0,
                    180 -
                    (now - startTime) / 1000
                );

                drawText(
                    canvas,
                    "剩余 " + seconds + "秒",
                    900, 75, 23,
                    Color.WHITE
                );
            }

            // 左侧移动摇杆

            p.setColor(
                Color.argb(90, 255, 255, 255)
            );

            canvas.drawCircle(
                130, 580, 85, p
            );

            p.setColor(
                Color.argb(170, 0, 220, 255)
            );

            canvas.drawCircle(
                130 + joyX * 55,
                580 + joyY * 55,
                32,
                p
            );

            drawText(
                canvas,
                "移动",
                100, 695, 24,
                Color.WHITE
            );

            // 右侧射击按钮

            p.setColor(
                Color.argb(150, 230, 60, 60)
            );

            canvas.drawCircle(
                1140, 580, 70, p
            );

            drawText(
                canvas,
                "射击",
                1110, 590, 26,
                Color.WHITE
            );

            // 换弹按钮

            p.setColor(
                Color.argb(160, 60, 130, 230)
            );

            canvas.drawCircle(
                980, 630, 43, p
            );

            drawText(
                canvas,
                "换弹",
                955, 638, 23,
                Color.WHITE
            );

            // 退出按钮

            p.setColor(
                Color.rgb(80, 90, 110)
            );

            canvas.drawRoundRect(
                new RectF(
                    1150, 10, 1265, 65
                ),
                8, 8, p
            );

            drawText(
                canvas,
                "退出",
                1175, 46, 25,
                Color.WHITE
            );

            if (reloading) {

                drawText(
                    canvas,
                    "正在换弹...",
                    540, 110, 26,
                    Color.YELLOW
                );
            }

            canvas.restore();

            if (active) {
                postInvalidateOnAnimation();
            }
        }

        // ==========================
        // 多点触控操作
        // ==========================

        void moveJoystick(float x, float y) {

            float dx = x - 130;
            float dy = y - 580;

            float length =
                (float)Math.hypot(dx, dy);

            float divisor = Math.max(
                55,
                length
            );

            joyX = dx / divisor;
            joyY = dy / divisor;
        }

        @Override
        public boolean onTouchEvent(
            MotionEvent event
        ) {

            if (!active) return true;

            int action = event.getActionMasked();

            int index = event.getActionIndex();

            float sx = worldW /
                Math.max(1, getWidth());

            float sy = worldH /
                Math.max(1, getHeight());

            if (
                action == MotionEvent.ACTION_DOWN ||
                action == MotionEvent.ACTION_POINTER_DOWN
            ) {

                float x = event.getX(index) * sx;
                float y = event.getY(index) * sy;

                int id = event.getPointerId(index);

                if (x > 1150 && y < 65) {

                    active = false;

                    showMenu();

                    return true;
                }

                if (
                    distance(x, y, 980, 630) < 50
                ) {

                    reload(
                        android.os.SystemClock
                            .elapsedRealtime()
                    );

                    return true;
                }

                if (
                    x < 300 &&
                    y > 430 &&
                    movePointer == -1
                ) {

                    movePointer = id;

                    moveJoystick(x, y);

                } else if (aimPointer == -1) {

                    aimPointer = id;

                    if (
                        distance(
                            x, y, 1140, 580
                        ) >= 75
                    ) {

                        aimX = x;
                        aimY = y;
                    }

                    firing = true;
                }

            } else if (
                action == MotionEvent.ACTION_MOVE
            ) {

                for (
                    int i = 0;
                    i < event.getPointerCount();
                    i++
                ) {

                    int id =
                        event.getPointerId(i);

                    float x = event.getX(i) * sx;
                    float y = event.getY(i) * sy;

                    if (id == movePointer) {

                        moveJoystick(x, y);

                    } else if (
                        id == aimPointer &&
                        distance(
                            x, y, 1140, 580
                        ) >= 75
                    ) {

                        aimX = x;
                        aimY = y;
                    }
                }

            } else if (
                action == MotionEvent.ACTION_UP ||
                action == MotionEvent.ACTION_POINTER_UP
            ) {

                int id =
                    event.getPointerId(index);

                if (id == movePointer) {

                    movePointer = -1;

                    joyX = 0;
                    joyY = 0;
                }

                if (id == aimPointer) {

                    aimPointer = -1;

                    firing = false;
                }

            } else if (
                action == MotionEvent.ACTION_CANCEL
            ) {

                movePointer = -1;
                aimPointer = -1;

                joyX = 0;
                joyY = 0;

                firing = false;
            }

            return true;
        }
    }

    @Override
    public void onBackPressed() {

        showMenu();
    }

    @Override
    protected void onPause() {

        super.onPause();

        if (gameView != null) {

            gameView.firing = false;
            gameView.joyX = 0;
            gameView.joyY = 0;
            gameView.movePointer = -1;
            gameView.aimPointer = -1;
        }
    }

    @Override
    protected void onDestroy() {

        if (gameView != null) {

            gameView.active = false;
        }

        super.onDestroy();
    }
}
