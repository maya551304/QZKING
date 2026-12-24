package com.qzking.game;

import android.view.View;
import android.view.MotionEvent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.Path;
import android.content.Context;
import android.os.SystemClock;
import android.app.AlertDialog;

import java.util.ArrayList;
import java.util.Random;

public class GameView extends View {

    // =================================
    // QZKING V3.0 BATTLE ENGINE
    // =================================

    MainActivity host;

    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Random random = new Random();

    boolean active = true;
    boolean finished = false;

    int mode;

    long startTime;
    long lastUpdate;

    int blueScore = 0;
    int redScore = 0;

    int playerKills = 0;

    int selectedSlot = 0;

    float screenW;
    float screenH;

    float cameraX;
    float cameraY;

    float joyX;
    float joyY;

    float moveX;
    float moveY;

    boolean joystick = false;
    boolean firing = false;

    int joystickPointer = -1;

    float fireX;
    float fireY;

    float aimX = 1;
    float aimY = 0;

    // =================================
    // 地图
    // =================================

    final float MAP_W = 2400;
    final float MAP_H = 1600;

    ArrayList<RectF> obstacles =
        new ArrayList<>();

    // =================================
    // 战斗人物
    // =================================

    class Fighter {

        float x;
        float y;

        float vx;
        float vy;

        float speed = 145;

        float hp = 100;

        float armor;

        float maxArmor;

        float reduction;

        float radius = 22;

        int team;

        int role;

        int kills;

        int deaths;

        int weaponSlot;

        int color;

        long nextShot;

        long respawnTime;

        boolean dead = false;

        boolean player = false;

        String name;

        Fighter(
            float x,
            float y,
            int team,
            int role,
            String name
        ) {

            this.x = x;
            this.y = y;

            this.team = team;

            this.role = role;

            this.name = name;

            color = team == 0
                ? 0xFF35B9FF
                : 0xFFFF5353;

            if(team == 0) {

                armor = host.currentArmor().durability;

                maxArmor = armor;

                reduction =
                    host.currentArmor().reduction;

            } else {

                int a = random.nextInt(3);

                armor = new int[]{
                    50, 100, 150
                }[a];

                maxArmor = armor;

                reduction = new float[]{
                    0.20f,
                    0.35f,
                    0.50f
                }[a];
            }
        }
    }

    Fighter player;

    ArrayList<Fighter> fighters =
        new ArrayList<>();

    // =================================
    // 子弹
    // =================================

    class Bullet {

        float x;
        float y;

        float vx;
        float vy;

        float damage;

        float range;

        float travelled;

        int team;

        Fighter owner;

        Bullet(
            Fighter owner,
            float x,
            float y,
            float vx,
            float vy,
            float damage,
            float range
        ) {

            this.owner = owner;

            this.x = x;
            this.y = y;

            this.vx = vx;
            this.vy = vy;

            this.damage = damage;
            this.range = range;

            this.team = owner.team;
        }
    }

    ArrayList<Bullet> bullets =
        new ArrayList<>();

    // =================================
    // 玩家武器状态
    // =================================

    MainActivity.WeaponState[] weaponStates =
        new MainActivity.WeaponState[4];

    // =================================
    // 初始化
    // =================================

    public GameView(
        MainActivity activity,
        int gameMode
    ) {

        super(activity);

        host = activity;

        mode = gameMode;

        setFocusable(true);

        setLayerType(
            View.LAYER_TYPE_SOFTWARE,
            null
        );

        startTime =
            SystemClock.uptimeMillis();

        lastUpdate = startTime;

        for(int i = 0; i < 4; i++) {

            weaponStates[i] =
                host.new WeaponState(
                    host.getSlotWeapon(i)
                );
        }

        if(mode == MainActivity.MODE_SNIPER) {

            selectedSlot =
                MainActivity.SLOT_SNIPER;

        } else if(mode == MainActivity.MODE_PISTOL) {

            selectedSlot =
                MainActivity.SLOT_PISTOL;

        } else if(mode == MainActivity.MODE_KNIFE) {

            selectedSlot =
                MainActivity.SLOT_KNIFE;

        }

        createMap();

        createBattle();

    }

    // =================================
    // 创建地图
    // =================================

    void createMap() {

        obstacles.clear();

        obstacles.add(
            new RectF(
                650, 350,
                900, 650
            )
        );

        obstacles.add(
            new RectF(
                1300, 250,
                1550, 500
            )
        );

        obstacles.add(
            new RectF(
                950, 900,
                1200, 1100
            )
        );

        obstacles.add(
            new RectF(
                300, 1100,
                550, 1300
            )
        );

        obstacles.add(
            new RectF(
                1800, 850,
                2050, 1100
            )
        );
    }

    // =================================
    // 创建战场
    // =================================

    void createBattle() {

        fighters.clear();

        bullets.clear();

        blueScore = 0;

        redScore = 0;

        playerKills = 0;

        player = new Fighter(
            350,
            800,
            0,
            0,
            "YOU"
        );

        player.player = true;

        fighters.add(player);

        // 蓝队AI

        String[] blueNames = {
            "BLUE-01",
            "BLUE-02",
            "BLUE-03",
            "BLUE-04"
        };

        for(int i = 0; i < 4; i++) {

            Fighter bot = new Fighter(
                250 + i * 90,
                500 + i * 200,
                0,
                random.nextInt(5),
                blueNames[i]
            );

            fighters.add(bot);
        }

        // 红队AI

        String[] redNames = {
            "RED-01",
            "RED-02",
            "RED-03",
            "RED-04",
            "RED-05"
        };

        for(int i = 0; i < 5; i++) {

            Fighter bot = new Fighter(
                1950 + random.nextInt(150),
                350 + i * 230,
                1,
                random.nextInt(5),
                redNames[i]
            );

            fighters.add(bot);
        }
    }

    // =================================
    // 游戏主循环
    // =================================

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        screenW = getWidth();

        screenH = getHeight();

        long now =
            SystemClock.uptimeMillis();

        float dt = Math.min(
            0.05f,
            (now - lastUpdate) / 1000f
        );

        lastUpdate = now;

        if(active && !finished) {

            updateGame(dt, now);
        }

        drawWorld(canvas);

        drawInterface(canvas);

        if(finished) {

            drawResult(canvas);
        }

        if(active && !finished) {

            postInvalidateDelayed(16);
        }
    }

    // =================================
    // 游戏更新
    // =================================

    void updateGame(
        float dt,
        long now
    ) {

        updatePlayer(dt, now);

        updateAI(dt, now);

        updateBullets(dt);

        updateWeaponStates(now);

        checkVictory();

    }

    // =================================
    // 更新武器
    // =================================

    void updateWeaponStates(long now) {

        for(int i = 0; i < 4; i++) {

            weaponStates[i].update(now);
        }
    }

    // =================================
    // 玩家移动
    // =================================

    void updatePlayer(
        float dt,
        long now
    ) {

        if(player.dead) {

            if(now >= player.respawnTime) {

                respawn(player);
            }

            return;
        }

        float length =
            (float)Math.sqrt(
                moveX * moveX +
                moveY * moveY
            );

        if(length > 0.05f) {

            float dx = moveX / Math.max(1, length);

            float dy = moveY / Math.max(1, length);

            player.x += dx * player.speed * dt;

            player.y += dy * player.speed * dt;

            aimX = dx;
            aimY = dy;
        }

        player.x = clamp(
            player.x,
            30,
            MAP_W - 30
        );

        player.y = clamp(
            player.y,
            30,
            MAP_H - 30
        );

        if(firing) {

            firePlayer(now);
        }
    }

    // =================================
    // 玩家射击
    // =================================

    void firePlayer(long now) {

        if(player.dead) return;

        MainActivity.WeaponState state =
            weaponStates[selectedSlot];

        MainActivity.Weapon weapon =
            state.weapon;

        if(state.reloading) return;

        if(now - state.lastShot <
            weapon.interval) {

            return;
        }

        if(weapon.type != MainActivity.KNIFE &&
            state.ammo <= 0) {

            state.beginReload(now);

            return;
        }

        Fighter target =
            nearestEnemy(player);

        if(target == null) return;

        float dx = target.x - player.x;

        float dy = target.y - player.y;

        float distance =
            (float)Math.sqrt(
                dx * dx + dy * dy
            );

        if(distance > weapon.range) {

            return;
        }

        dx /= Math.max(1, distance);

        dy /= Math.max(1, distance);

        aimX = dx;
        aimY = dy;

        if(weapon.type == MainActivity.KNIFE) {

            applyDamage(
                target,
                weapon.damage,
                player
            );

        } else {

            state.ammo--;

            float speed =
                weapon.type == MainActivity.SNIPER
                    ? 1250
                    : 850;

            bullets.add(
                new Bullet(
                    player,
                    player.x,
                    player.y,
                    dx * speed,
                    dy * speed,
                    weapon.damage,
                    weapon.range
                )
            );
        }

        state.lastShot = now;
    }

    // =================================
    // AI系统
    // =================================

    void updateAI(
        float dt,
        long now
    ) {

        for(Fighter bot : fighters) {

            if(bot.player || bot.dead) {

                continue;
            }

            Fighter target =
                nearestOpponent(bot);

            if(target == null) continue;

            float dx =
                target.x - bot.x;

            float dy =
                target.y - bot.y;

            float distance =
                (float)Math.sqrt(
                    dx * dx + dy * dy
                );

            if(distance < 1) continue;

            dx /= distance;

            dy /= distance;

            float desiredDistance =
                bot.role == 1
                    ? 650
                    : bot.role == 4
                        ? 65
                        : 300;

            // AI移动

            if(distance > desiredDistance) {

                bot.x +=
                    dx * bot.speed * dt;

                bot.y +=
                    dy * bot.speed * dt;

            } else if(distance <
                desiredDistance * 0.55f) {

                bot.x -=
                    dx * bot.speed * dt;

                bot.y -=
                    dy * bot.speed * dt;
            }

            // 防止走出地图

            bot.x = clamp(
                bot.x,
                30,
                MAP_W - 30
            );

            bot.y = clamp(
                bot.y,
                30,
                MAP_H - 30
            );

            // AI攻击

            if(now >= bot.nextShot &&
               distance < 750) {

                aiAttack(
                    bot,
                    target,
                    now
                );
            }
        }
    }

    // =================================
    // AI攻击
    // =================================

    void aiAttack(
        Fighter bot,
        Fighter target,
        long now
    ) {

        if(target.dead) return;

        float dx =
            target.x - bot.x;

        float dy =
            target.y - bot.y;

        float distance =
            (float)Math.sqrt(
                dx * dx +
                dy * dy
            );

        if(distance < 1) return;

        dx /= distance;
        dy /= distance;

        float damage =
            bot.role == 1
                ? 35
                : bot.role == 2
                    ? 16
                    : bot.role == 4
                        ? 38
                        : 20;

        if(bot.role == 4 &&
           distance < 90) {

            applyDamage(
                target,
                damage,
                bot
            );

        } else {

            float accuracy =
                0.88f +
                random.nextFloat() * 0.12f;

            float spread =
                (1 - accuracy) * 0.25f;

            dx +=
                (random.nextFloat() - 0.5f)
                * spread;

            dy +=
                (random.nextFloat() - 0.5f)
                * spread;

            bullets.add(
                new Bullet(
                    bot,
                    bot.x,
                    bot.y,
                    dx * 800,
                    dy * 800,
                    damage,
                    800
                )
            );
        }

        bot.nextShot =
            now + (
                bot.role == 1
                    ? 1100
                    : 450
            );
    }

    // =================================
    // 子弹更新
    // =================================

    void updateBullets(float dt) {

        ArrayList<Bullet> remove =
            new ArrayList<>();

        for(Bullet b : bullets) {

            float dx = b.vx * dt;

            float dy = b.vy * dt;

            b.x += dx;

            b.y += dy;

            b.travelled +=
                (float)Math.sqrt(
                    dx * dx +
                    dy * dy
                );

            if(b.travelled > b.range) {

                remove.add(b);

                continue;
            }

            if(b.x < 0 ||
               b.y < 0 ||
               b.x > MAP_W ||
               b.y > MAP_H) {

                remove.add(b);

                continue;
            }

            if(hitObstacle(b.x, b.y)) {

                remove.add(b);

                continue;
            }

            for(Fighter f : fighters) {

                if(f.dead ||
                   f.team == b.team) {

                    continue;
                }

                float distance =
                    distance(
                        b.x,
                        b.y,
                        f.x,
                        f.y
                    );

                if(distance <
                    f.radius + 8) {

                    applyDamage(
                        f,
                        b.damage,
                        b.owner
                    );

                    remove.add(b);

                    break;
                }
            }
        }

        bullets.removeAll(remove);
    }

    // =================================
    // 伤害系统
    // =================================

    void applyDamage(
        Fighter target,
        float damage,
        Fighter attacker
    ) {

        if(target.dead) return;

        float absorbed = 0;

        if(target.armor > 0) {

            absorbed =
                Math.min(
                    target.armor,
                    damage * target.reduction
                );

            target.armor -= absorbed;
        }

        float actual =
            damage - absorbed;

        target.hp -= actual;

        if(target.hp <= 0) {

            target.hp = 0;

            kill(target, attacker);
        }
    }

    // =================================
    // 击败角色
    // =================================

    void kill(
        Fighter victim,
        Fighter attacker
    ) {

        if(victim.dead) return;

        victim.dead = true;

        victim.deaths++;

        victim.respawnTime =
            SystemClock.uptimeMillis()
            + 3000;

        if(attacker != null) {

            attacker.kills++;

            if(attacker.team == 0) {

                blueScore++;

            } else {

                redScore++;
            }

            if(attacker.player) {

                playerKills++;
            }
        }
    }

    // =================================
    // 复活
    // =================================

    void respawn(Fighter f) {

        f.dead = false;

        f.hp = 100;

        f.armor = f.maxArmor;

        if(f.team == 0) {

            f.x = 350 +
                random.nextInt(200);

            f.y = 400 +
                random.nextInt(700);

        } else {

            f.x = 1900 +
                random.nextInt(200);

            f.y = 400 +
                random.nextInt(700);
        }
    }

    // =================================
    // 寻找最近敌人
    // =================================

    Fighter nearestEnemy(Fighter f) {

        return nearestOpponent(f);
    }

    Fighter nearestOpponent(Fighter f) {

        Fighter result = null;

        float min = Float.MAX_VALUE;

        for(Fighter other : fighters) {

            if(other == f ||
               other.dead ||
               other.team == f.team) {

                continue;
            }

            float d = distance(
                f.x,
                f.y,
                other.x,
                other.y
            );

            if(d < min) {

                min = d;

                result = other;
            }
        }

        return result;
    }

    // =================================
    // 地图碰撞
    // =================================

    boolean hitObstacle(
        float x,
        float y
    ) {

        for(RectF r : obstacles) {

            if(r.contains(x, y)) {

                return true;
            }
        }

        return false;
    }

    // =================================
    // 胜负判定
    // =================================

    void checkVictory() {

        if(mode == MainActivity.MODE_TRAINING) {

            return;
        }

        if(blueScore >= 30 ||
           redScore >= 30) {

            finishMatch(
                blueScore >= redScore
            );
        }
    }

    // =================================
    // 比赛结算
    // =================================

    void finishMatch(boolean win) {

        if(finished) return;

        finished = true;

        if(mode != MainActivity.MODE_TRAINING) {

            if(win) {

                host.totalWins++;

                host.points += 25;

            } else {

                host.totalLosses++;

                host.points = Math.max(
                    0,
                    host.points - 10
                );
            }

            host.totalKills += playerKills;

            host.saveGame();
        }

        postDelayed(() -> {

            if(!active) return;

            new AlertDialog.Builder(host)

                .setTitle(
                    win ? "胜利！" : "失败！"
                )

                .setMessage(
                    "QZKING 战斗结算\n\n" +
                    "蓝队：" + blueScore +
                    "\n红队：" + redScore +
                    "\n个人击杀：" + playerKills +
                    "\n当前段位：" + host.rankName() +
                    "\n当前积分：" + host.points
                )

                .setCancelable(false)

                .setPositiveButton(
                    "返回大厅",
                    (d, w) -> {

                        active = false;

                        host.showMenu();
                    }
                )

                .show();

        }, 500);
    }

    // =================================
    // 世界绘制
    // =================================

    void drawWorld(Canvas c) {

        cameraX =
            player.x - screenW / 2;

        cameraY =
            player.y - screenH / 2;

        cameraX = clamp(
            cameraX,
            0,
            MAP_W - screenW
        );

        cameraY = clamp(
            cameraY,
            0,
            MAP_H - screenH
        );

        c.save();

        c.translate(
            -cameraX,
            -cameraY
        );

        drawMap(c);

        drawObstacles(c);

        drawBullets(c);

        drawFighters(c);

        c.restore();
    }

    // =================================
    // 绘制地图
    // =================================

    void drawMap(Canvas c) {

        c.drawColor(
            0xFF17251F
        );

        p.setColor(
            0xFF25382E
        );

        p.setStrokeWidth(1);

        for(int x = 0;
            x <= MAP_W;
            x += 100) {

            c.drawLine(
                x, 0,
                x, MAP_H,
                p
            );
        }

        for(int y = 0;
            y <= MAP_H;
            y += 100) {

            c.drawLine(
                0, y,
                MAP_W, y,
                p
            );
        }

        p.setColor(0xFF526A55);

        p.setStyle(Paint.Style.STROKE);

        p.setStrokeWidth(8);

        c.drawRect(
            0, 0,
            MAP_W, MAP_H,
            p
        );

        p.setStyle(Paint.Style.FILL);
    }

    // =================================
    // 绘制障碍物
    // =================================

    void drawObstacles(Canvas c) {

        for(RectF r : obstacles) {

            p.setColor(0xFF46515B);

            c.drawRoundRect(
                r,
                12, 12,
                p
            );

            p.setColor(0xFF68737D);

            p.setStyle(
                Paint.Style.STROKE
            );

            p.setStrokeWidth(5);

            c.drawRoundRect(
                r,
                12, 12,
                p
            );

            p.setStyle(
                Paint.Style.FILL
            );
        }
    }

    // =================================
    // 绘制人物
    // =================================

    void drawFighters(Canvas c) {

        for(Fighter f : fighters) {

            if(f.dead) continue;

            int color = f.color;

            p.setColor(
                0x55000000
            );

            c.drawCircle(
                f.x + 5,
                f.y + 7,
                25,
                p
            );

            // 身体

            p.setColor(color);

            c.drawCircle(
                f.x,
                f.y,
                22,
                p
            );

            // 头部

            p.setColor(
                0xFFFFC49A
            );

            c.drawCircle(
                f.x,
                f.y - 15,
                10,
                p
            );

            // 头盔

            p.setColor(
                0xFF303C4C
            );

            c.drawArc(
                f.x - 11,
                f.y - 26,
                f.x + 11,
                f.y - 5,
                180,
                180,
                true,
                p
            );

            // 防弹衣

            int armorColor =
                f.maxArmor >= 150
                    ? 0xFFFFC342
                    : f.maxArmor >= 100
                        ? 0xFF399BDF
                        : 0xFF82918A;

            p.setColor(
                armorColor
            );

            c.drawRoundRect(
                f.x - 15,
                f.y - 8,
                f.x + 15,
                f.y + 13,
                5,
                5,
                p
            );

            // 血条背景

            p.setColor(
                0xFF333333
            );

            c.drawRect(
                f.x - 25,
                f.y - 43,
                f.x + 25,
                f.y - 37,
                p
            );

            // 血条

            p.setColor(
                0xFF42E879
            );

            c.drawRect(
                f.x - 25,
                f.y - 43,
                f.x - 25 +
                    50 * f.hp / 100f,
                f.y - 37,
                p
            );

            // 防具耐久

            if(f.armor > 0) {

                p.setColor(
                    0xFF41BFFF
                );

                c.drawRect(
                    f.x - 20,
                    f.y + 29,
                    f.x - 20 +
                        40 * f.armor /
                        Math.max(1, f.maxArmor),
                    f.y + 33,
                    p
                );
            }

            // 名称

            p.setColor(
                Color.WHITE
            );

            p.setTextSize(14);

            p.setTextAlign(
                Paint.Align.CENTER
            );

            c.drawText(
                f.name,
                f.x,
                f.y - 50,
                p
            );

            if(f.player) {

                p.setColor(
                    0xFFFFFF00
                );

                p.setTextSize(17);

                c.drawText(
                    "YOU",
                    f.x,
                    f.y - 65,
                    p
                );
            }
        }
    }

    // =================================
    // 绘制子弹
    // =================================

    void drawBullets(Canvas c) {

        for(Bullet b : bullets) {

            p.setColor(
                b.team == 0
                    ? 0xFF53DFFF
                    : 0xFFFF6868
            );

            p.setStrokeWidth(5);

            c.drawCircle(
                b.x,
                b.y,
                5,
                p
            );
        }
    }

    // =================================
    // UI绘制
    // =================================

    void box(
        Canvas c,
        float x,
        float y,
        float w,
        float h,
        int color
    ) {

        p.setColor(color);

        p.setStyle(
            Paint.Style.FILL
        );

        c.drawRoundRect(
            x, y,
            x + w,
            y + h,
            12, 12,
            p
        );
    }

    void label(
        Canvas c,
        String s,
        float x,
        float y,
        int size,
        int color
    ) {

        p.setColor(color);

        p.setTextSize(size);

        p.setTypeface(
            android.graphics.Typeface.DEFAULT_BOLD
        );

        p.setTextAlign(
            Paint.Align.LEFT
        );

        c.drawText(
            s, x, y, p
        );
    }

    // =================================
    // 游戏界面
    // =================================

    void drawInterface(Canvas c) {

        // 顶部计分板

        box(
            c,
            screenW / 2 - 150,
            12,
            300,
            52,
            0xDD111A28
        );

        label(
            c,
            "BLUE  " + blueScore,
            screenW / 2 - 135,
            45,
            21,
            0xFF42BFFF
        );

        label(
            c,
            "RED  " + redScore,
            screenW / 2 + 45,
            45,
            21,
            0xFFFF5757
        );

        // 当前武器

        MainActivity.Weapon weapon =
            host.getSlotWeapon(selectedSlot);

        box(
            c,
            12,
            screenH - 95,
            210,
            80,
            0xDD111A28
        );

        label(
            c,
            weapon.name,
            23,
            screenH - 65,
            15,
            host.weaponColor(weapon)
        );

        label(
            c,
            weaponStates[selectedSlot].ammoText(),
            23,
            screenH - 34,
            18,
            Color.WHITE
        );

        // 左侧摇杆

        p.setColor(
            0x553FFFFFF
        );

        c.drawCircle(
            90,
            screenH - 115,
            65,
            p
        );

        p.setColor(
            0xAAFFFFFF
        );

        c.drawCircle(
            90 + moveX * 28,
            screenH - 115 + moveY * 28,
            25,
            p
        );

        // 右侧射击按钮

        box(
            c,
            screenW - 115,
            screenH - 145,
            95,
            95,
            firing
                ? 0xFFFF4141
                : 0xCCAA3030
        );

        label(
            c,
            "射击",
            screenW - 92,
            screenH - 88,
            24,
            Color.WHITE
        );

        // 换弹按钮

        box(
            c,
            screenW - 110,
            screenH - 225,
            85,
            55,
            0xDD344C68
        );

        label(
            c,
            "换弹",
            screenW - 88,
            screenH - 190,
            18,
            Color.WHITE
        );

        // 四武器切换按钮

        for(int i = 0; i < 4; i++) {

            float x =
                screenW - 240 + i * 58;

            box(
                c,
                x,
                80,
                52,
                48,
                selectedSlot == i
                    ? 0xFF178BC4
                    : 0xDD26364B
            );

            String[] names = {
                "步枪",
                "狙击",
                "手枪",
                "刀"
            };

            label(
                c,
                names[i],
                x + 5,
                109,
                14,
                Color.WHITE
            );
        }

        // 玩家血量

        box(
            c,
            12,
            12,
            155,
            50,
            0xDD111A28
        );

        label(
            c,
            "HP " + (int)player.hp,
            23,
            44,
            19,
            0xFF42E879
        );

        // 防具

        label(
            c,
            "护甲 " + (int)player.armor,
            180,
            44,
            17,
            0xFF48C9FF
        );

        // 操作提示

        label(
            c,
            "拖动摇杆移动 · 点击武器切换",
            15,
            screenH - 12,
            12,
            0xFFCCCCCC
        );
    }

    // =================================
    // 结算画面
    // =================================

    void drawResult(Canvas c) {

        p.setColor(
            0xCC000000
        );

        c.drawRect(
            0, 0,
            screenW,
            screenH,
            p
        );

        String result =
            blueScore >= redScore
                ? "VICTORY"
                : "DEFEAT";

        p.setTextAlign(
            Paint.Align.CENTER
        );

        p.setTextSize(48);

        p.setColor(
            blueScore >= redScore
                ? 0xFF42E8A0
                : 0xFFFF5555
        );

        c.drawText(
            result,
            screenW / 2,
            screenH / 2,
            p
        );

        p.setTextSize(22);

        p.setColor(Color.WHITE);

        c.drawText(
            "BLUE " + blueScore +
            "  :  " +
            redScore + " RED",
            screenW / 2,
            screenH / 2 + 50,
            p
        );
    }

    // =================================
    // 触摸控制
    // =================================

    @Override
    public boolean onTouchEvent(
        MotionEvent event
    ) {

        float x = event.getX();

        float y = event.getY();

        int action =
            event.getActionMasked();

        if(finished) {

            return true;
        }

        switch(action) {

            case MotionEvent.ACTION_DOWN:

                handleTouchDown(x, y);

                return true;

            case MotionEvent.ACTION_POINTER_DOWN:

                if(x < screenW * 0.42f) {

                    joystick = true;

                    joystickPointer =
                        event.getPointerId(
                            event.getActionIndex()
                        );
                }

                return true;

            case MotionEvent.ACTION_MOVE:

                updateTouch(event);

                return true;

            case MotionEvent.ACTION_POINTER_UP:

            case MotionEvent.ACTION_UP:

            case MotionEvent.ACTION_CANCEL:

                joystick = false;

                joystickPointer = -1;

                firing = false;

                moveX = 0;

                moveY = 0;

                return true;
        }

        return true;
    }

    // =================================
    // 按钮识别
    // =================================

    void handleTouchDown(
        float x,
        float y
    ) {

        // 武器切换

        if(y >= 75 &&
           y <= 140 &&
           x >= screenW - 245) {

            int slot =
                (int)(
                    (x - (screenW - 240))
                    / 58
                );

            if(slot >= 0 &&
               slot < 4) {

                selectedSlot = slot;

                invalidate();

                return;
            }
        }

        // 换弹

        if(x > screenW - 120 &&
           y > screenH - 235 &&
           y < screenH - 155) {

            weaponStates[selectedSlot]
                .beginReload(
                    SystemClock.uptimeMillis()
                );

            return;
        }

        // 射击

        if(x > screenW - 130 &&
           y > screenH - 155) {

            firing = true;

            return;
        }

        // 摇杆

        if(x < screenW * 0.42f &&
           y > screenH * 0.45f) {

            joystick = true;

            joyX = x;

            joyY = y;

            moveX = clamp(
                (x - 90) / 65f,
                -1,
                1
            );

            moveY = clamp(
                (y - (screenH - 115)) / 65f,
                -1,
                1
            );
        }
    }

    // =================================
    // 摇杆移动
    // =================================

    void updateTouch(
        MotionEvent event
    ) {

        if(!joystick) return;

        int index =
            event.findPointerIndex(
                joystickPointer
            );

        if(index < 0) {

            index = 0;
        }

        float x =
            event.getX(index);

        float y =
            event.getY(index);

        float dx = x - 90;

        float dy =
            y - (screenH - 115);

        float distance =
            (float)Math.sqrt(
                dx * dx +
                dy * dy
            );

        if(distance > 65) {

            dx = dx / distance * 65;

            dy = dy / distance * 65;
        }

        moveX = dx / 65;

        moveY = dy / 65;
    }

    // =================================
    // 工具函数
    // =================================

    float distance(
        float x1,
        float y1,
        float x2,
        float y2
    ) {

        float dx = x2 - x1;

        float dy = y2 - y1;

        return (float)Math.sqrt(
            dx * dx + dy * dy
        );
    }

    float clamp(
        float value,
        float min,
        float max
    ) {

        return Math.max(
            min,
            Math.min(max, value)
        );
    }

    // =================================
    // 生命周期
    // =================================

    @Override
    protected void onDetachedFromWindow() {

        active = false;

        super.onDetachedFromWindow();
    }
}
