package com.qzking.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

public class GameView extends View {

    // =====================================
    // QZKING V3.1 GAME ENGINE
    // =====================================

    MainActivity host;

    boolean active = true;

    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Random random = new Random();

    int mode;

    float screenW;
    float screenH;

    long lastTime;

    int playerHP = 100;
    int playerArmor;

    int kills = 0;
    int deaths = 0;

    int blueScore = 0;
    int redScore = 0;

    int maxScore = 30;

    float playerX = 1100;
    float playerY = 800;

    float cameraX;
    float cameraY;

    float playerSpeed = 260;

    float aimX = 0;
    float aimY = -1;

    boolean firing = false;
    boolean sprinting = false;

    float moveX;
    float moveY;

    int currentSlot = 0;

    MainActivity.Weapon weapon;

    int ammo;
    int reserveAmmo;

    boolean reloading = false;

    long reloadEnd;
    long lastShot;

    float damageFlash;
    float gameTime;

    boolean gameFinished = false;

    int joyPointer = -1;
    int aimPointer = -1;
    int firePointer = -1;

    float cameraShake;

    // UI尺寸统一放大
    float characterSize = 110f;
    float playerCharacterSize = 125f;
    float bulletSize = 14f;

    // =====================================
    // 数据结构
    // =====================================

    class Fighter {

        float x;
        float y;

        float hp = 100;
        float armor;

        float speed;

        float attackTimer;
        float shootTimer;

        float radius = 35;

        boolean enemy;
        boolean player;
        boolean dead;

        int role;

        String name;

        Fighter(
                float x,
                float y,
                boolean enemy,
                boolean player,
                String name,
                int role
        ) {

            this.x = x;
            this.y = y;

            this.enemy = enemy;
            this.player = player;

            this.name = name;
            this.role = role;

            speed = 100 + random.nextInt(45);
        }
    }

    class Bullet {

        float x;
        float y;

        float vx;
        float vy;

        float damage;

        float life = 2.5f;

        boolean enemy;

        float radius = bulletSize;

        Bullet(
                float x,
                float y,
                float vx,
                float vy,
                float damage,
                boolean enemy
        ) {

            this.x = x;
            this.y = y;

            this.vx = vx;
            this.vy = vy;

            this.damage = damage;

            this.enemy = enemy;
        }
    }

    class Obstacle {

        float x;
        float y;

        float w;
        float h;

        Obstacle(
                float x,
                float y,
                float w,
                float h
        ) {

            this.x = x;
            this.y = y;

            this.w = w;
            this.h = h;
        }
    }

    ArrayList<Fighter> fighters =
            new ArrayList<>();

    ArrayList<Bullet> bullets =
            new ArrayList<>();

    ArrayList<Obstacle> obstacles =
            new ArrayList<>();

    // =====================================
    // 构造函数
    // =====================================

    public GameView(
            MainActivity activity,
            int gameMode
    ) {

        super(activity);

        host = activity;

        mode = gameMode;

        setFocusable(true);
        setFocusableInTouchMode(true);

        setBackgroundColor(Color.BLACK);

        playerArmor =
                host.currentArmor().durability;

        initMap();
        initPlayer();
        initTeams();
        initWeapon();

        lastTime =
                System.currentTimeMillis();
    }

    // =====================================
    // HUD刷新
    // 修复之前的 updateHUD() 编译错误
    // =====================================

    void updateHUD() {

        postInvalidateOnAnimation();

    }

    // =====================================
    // 地图
    // =====================================

    void initMap() {

        obstacles.clear();

        obstacles.add(
                new Obstacle(500, 400, 220, 220)
        );

        obstacles.add(
                new Obstacle(1100, 250, 250, 220)
        );

        obstacles.add(
                new Obstacle(1650, 550, 230, 230)
        );

        obstacles.add(
                new Obstacle(650, 1050, 240, 220)
        );

        obstacles.add(
                new Obstacle(1400, 1150, 260, 200)
        );

        obstacles.add(
                new Obstacle(1000, 800, 180, 150)
        );
    }

    // =====================================
    // 初始化玩家
    // =====================================

    void initPlayer() {

        playerX = 1100;
        playerY = 800;

        playerHP = 100;

        playerArmor =
                host.currentArmor().durability;

        kills = 0;
        deaths = 0;

        blueScore = 0;
        redScore = 0;

        gameTime = 0;

        damageFlash = 0;
        cameraShake = 0;

        gameFinished = false;

        moveX = 0;
        moveY = 0;

        firing = false;
        sprinting = false;

        aimX = 0;
        aimY = -1;

        joyPointer = -1;
        aimPointer = -1;
        firePointer = -1;

        cameraX = 0;
        cameraY = 0;
    }

    // =====================================
    // 初始化队伍
    // =====================================

    void initTeams() {

        fighters.clear();
        bullets.clear();

        if (
                mode == MainActivity.MODE_TEAM ||
                mode == MainActivity.MODE_ELIMINATION
        ) {

            for (int i = 0; i < 4; i++) {

                fighters.add(
                        new Fighter(
                                850 + i * 110,
                                850 + (i % 2) * 120,
                                false,
                                false,
                                "BLUE-0" + (i + 1),
                                i % 5
                        )
                );
            }
        }

        int enemyCount =
                mode == MainActivity.MODE_TRAINING
                        ? 8
                        : 5;

        for (int i = 0; i < enemyCount; i++) {

            fighters.add(
                    new Fighter(
                            400 + random.nextInt(1300),
                            150 + random.nextInt(400),
                            true,
                            false,
                            "RED-0" + (i + 1),
                            random.nextInt(5)
                    )
            );
        }
    }

    // =====================================
    // 武器初始化
    // =====================================

    void initWeapon() {

        currentSlot = 0;

        weapon = host.getSlotWeapon(currentSlot);

        ammo = weapon.magazine;

        reserveAmmo = weapon.magazine * 3;

        reloading = false;

        reloadEnd = 0;
        lastShot = 0;
    }

    // =====================================
    // 武器切换
    // =====================================

    void switchWeapon(int slot) {

        if (slot < 0 || slot > 3) {
            return;
        }

        if (slot == currentSlot) {
            return;
        }

        currentSlot = slot;

        weapon = host.getSlotWeapon(slot);

        ammo = weapon.magazine;

        reserveAmmo = weapon.magazine * 3;

        reloading = false;

        updateHUD();
    }

    // =====================================
    // 换弹
    // =====================================

    void reloadWeapon() {

        if (reloading) {
            return;
        }

        if (weapon.type == MainActivity.KNIFE) {
            return;
        }

        if (ammo >= weapon.magazine) {
            return;
        }

        if (reserveAmmo <= 0) {
            return;
        }

        reloading = true;

        reloadEnd =
                System.currentTimeMillis()
                        + weapon.reloadTime;

        updateHUD();
    }

    void updateReload() {

        if (!reloading) {
            return;
        }

        if (System.currentTimeMillis() >= reloadEnd) {

            int needed =
                    weapon.magazine - ammo;

            int count =
                    Math.min(needed, reserveAmmo);

            ammo += count;

            reserveAmmo -= count;

            reloading = false;

            updateHUD();
        }
    }

    // =====================================
    // 射击
    // =====================================

    void shoot() {

        if (!active || gameFinished) {
            return;
        }

        if (reloading) {
            return;
        }

        long now =
                System.currentTimeMillis();

        if (now - lastShot < weapon.interval) {
            return;
        }

        lastShot = now;

        if (weapon.type == MainActivity.KNIFE) {

            knifeAttack();

            return;
        }

        if (ammo <= 0) {

            reloadWeapon();

            return;
        }

        ammo--;

        float spread =
                weapon.type == MainActivity.SNIPER
                        ? 0.008f
                        : 0.025f;

        float angle =
                (float) Math.atan2(aimY, aimX);

        angle +=
                (random.nextFloat() - 0.5f) * spread;

        float vx =
                (float) Math.cos(angle) * 1050;

        float vy =
                (float) Math.sin(angle) * 1050;

        bullets.add(
                new Bullet(
                        playerX,
                        playerY,
                        vx,
                        vy,
                        weapon.damage,
                        false
                )
        );

        cameraShake = 4;

        updateHUD();
    }

    // =====================================
    // 近战攻击
    // 修复击杀时修改集合的问题
    // =====================================

    void knifeAttack() {

        ArrayList<Fighter> targets =
                new ArrayList<>(fighters);

        for (Fighter f : targets) {

            if (f.dead || !f.enemy) {
                continue;
            }

            float d =
                    distance(
                            f.x,
                            f.y,
                            playerX,
                            playerY
                    );

            if (d < 130) {

                f.hp -= weapon.damage;

                if (f.hp <= 0) {
                    killEnemy(f);
                }
            }
        }
    }

    // =====================================
    // 击杀敌人
    // =====================================

    void killEnemy(Fighter f) {

        if (f.dead) {
            return;
        }

        f.dead = true;

        kills++;

        blueScore++;

        host.totalKills++;

        host.points += 10;

        host.saveGame();

        updateHUD();

        if (
                mode != MainActivity.MODE_TRAINING &&
                blueScore >= maxScore
        ) {

            finishGame(true);

        }

        if (
                mode != MainActivity.MODE_ELIMINATION &&
                !gameFinished
        ) {

            spawnEnemy();
        }
    }

    // =====================================
    // 生成敌人
    // =====================================

    void spawnEnemy() {

        float x =
                random.nextBoolean()
                        ? 200
                        : 2000;

        float y =
                150 + random.nextInt(1100);

        fighters.add(
                new Fighter(
                        x,
                        y,
                        true,
                        false,
                        "RED-" + (fighters.size() + 1),
                        random.nextInt(5)
                )
        );
    }

    // =====================================
    // AI射击
    // =====================================

    void enemyShoot(Fighter enemy) {

        float dx = playerX - enemy.x;
        float dy = playerY - enemy.y;

        float d =
                (float) Math.hypot(dx, dy);

        if (d > 750) {
            return;
        }

        float vx = dx / Math.max(1, d) * 550;
        float vy = dy / Math.max(1, d) * 550;

        bullets.add(
                new Bullet(
                        enemy.x,
                        enemy.y,
                        vx,
                        vy,
                        7,
                        true
                )
        );
    }

    // =====================================
    // AI更新
    // =====================================

    void updateAI(float dt) {

        for (Fighter f : fighters) {

            if (f.dead) {
                continue;
            }

            if (!f.enemy) {

                updateAlly(f, dt);

                continue;
            }

            float dx = playerX - f.x;
            float dy = playerY - f.y;

            float d =
                    (float) Math.hypot(dx, dy);

            if (d > 180) {

                f.x +=
                        dx / Math.max(1, d)
                                * f.speed * dt;

                f.y +=
                        dy / Math.max(1, d)
                                * f.speed * dt;
            }

            f.shootTimer -= dt;

            if (f.shootTimer <= 0 && d < 650) {

                f.shootTimer =
                        1.2f + random.nextFloat();

                enemyShoot(f);
            }

            avoidObstacles(f);

            f.x = clamp(f.x, 40, 2160);
            f.y = clamp(f.y, 40, 1360);
        }
    }

    // =====================================
    // 蓝队AI
    // =====================================

    void updateAlly(Fighter f, float dt) {

        Fighter target = null;

        float nearest = 99999;

        for (Fighter e : fighters) {

            if (e.dead || !e.enemy) {
                continue;
            }

            float d =
                    distance(
                            f.x,
                            f.y,
                            e.x,
                            e.y
                    );

            if (d < nearest) {

                nearest = d;

                target = e;
            }
        }

        if (target == null) {
            return;
        }

        float dx = target.x - f.x;
        float dy = target.y - f.y;

        if (nearest > 260) {

            f.x += dx / nearest * f.speed * dt;
            f.y += dy / nearest * f.speed * dt;
        }

        f.shootTimer -= dt;

        if (f.shootTimer <= 0 && nearest < 600) {

            f.shootTimer = 1.1f;

            float vx = dx / nearest * 650;
            float vy = dy / nearest * 650;

            bullets.add(
                    new Bullet(
                            f.x,
                            f.y,
                            vx,
                            vy,
                            15,
                            false
                    )
            );
        }

        avoidObstacles(f);
    }

    // =====================================
    // 障碍物碰撞
    // =====================================

    void avoidObstacles(Fighter f) {

        for (Obstacle o : obstacles) {

            if (
                    f.x > o.x - 35 &&
                    f.x < o.x + o.w + 35 &&
                    f.y > o.y - 35 &&
                    f.y < o.y + o.h + 35
            ) {

                float cx = o.x + o.w / 2;
                float cy = o.y + o.h / 2;

                float dx = f.x - cx;
                float dy = f.y - cy;

                if (Math.abs(dx) > Math.abs(dy)) {

                    f.x += Math.signum(dx) * 12;

                } else {

                    f.y += Math.signum(dy) * 12;
                }
            }
        }
    }

    // =====================================
    // 子弹更新
    // =====================================

    void updateBullets(float dt) {

        for (
                int i = bullets.size() - 1;
                i >= 0;
                i--
        ) {

            Bullet b = bullets.get(i);

            b.x += b.vx * dt;
            b.y += b.vy * dt;

            b.life -= dt;

            if (
                    b.life <= 0 ||
                    b.x < 0 ||
                    b.x > 2200 ||
                    b.y < 0 ||
                    b.y > 1400
            ) {

                bullets.remove(i);

                continue;
            }

            boolean hit = false;

            if (b.enemy) {

                float d =
                        distance(
                                b.x,
                                b.y,
                                playerX,
                                playerY
                        );

                if (d < 48) {

                    damagePlayer(b.damage);

                    hit = true;
                }

            } else {

                for (Fighter f : fighters) {

                    if (f.dead) {
                        continue;
                    }

                    if (b.enemy == f.enemy) {
                        continue;
                    }

                    float d =
                            distance(
                                    b.x,
                                    b.y,
                                    f.x,
                                    f.y
                            );

                    if (d < 48) {

                        f.hp -= b.damage;

                        if (f.hp <= 0 && f.enemy) {

                            killEnemy(f);
                        }

                        hit = true;

                        break;
                    }
                }
            }

            if (hit) {
                bullets.remove(i);
            }
        }
    }

    // =====================================
    // 玩家受伤
    // =====================================

    void damagePlayer(float damage) {

        if (gameFinished) {
            return;
        }

        float reduction =
                host.currentArmor().reduction;

        float actual =
                damage * (1 - reduction);

        if (playerArmor > 0) {

            int absorb =
                    Math.min(
                            playerArmor,
                            (int) Math.ceil(actual * 0.65f)
                    );

            playerArmor -= absorb;

            actual -= absorb;
        }

        playerHP -= (int) Math.ceil(actual);

        playerHP = Math.max(0, playerHP);

        damageFlash = 0.4f;

        cameraShake = 8;

        updateHUD();

        if (playerHP <= 0) {

            deaths++;

            redScore++;

            if (mode == MainActivity.MODE_TRAINING) {

                playerHP = 100;

                playerArmor =
                        host.currentArmor().durability;

                playerX = 1100;
                playerY = 800;

            } else {

                finishGame(false);
            }
        }
    }

    // =====================================
    // 游戏结算
    // =====================================

    void finishGame(boolean victory) {

        if (gameFinished) {
            return;
        }

        gameFinished = true;

        active = false;

        if (victory) {

            host.totalWins++;

            host.points += 50;

        } else {

            host.totalLosses++;

            host.points =
                    Math.max(0, host.points - 20);
        }

        host.saveGame();

        new android.app.AlertDialog.Builder(host)

                .setTitle(
                        victory
                                ? "任务胜利"
                                : "任务失败"
                )

                .setMessage(
                        "击败敌人：" + kills +
                                "\n蓝队得分：" + blueScore +
                                "\n红队得分：" + redScore +
                                "\n当前段位：" + host.rankName() +
                                "\n当前积分：" + host.points
                )

                .setPositiveButton(
                        "返回大厅",
                        (d, w) -> host.showMenu()
                )

                .setNegativeButton(
                        "重新开始",
                        (d, w) -> {

                            active = true;

                            initPlayer();

                            initTeams();

                            initWeapon();

                            lastTime =
                                    System.currentTimeMillis();

                            updateHUD();
                        }
                )

                .setOnCancelListener(
                        d -> host.showMenu()
                )

                .show();
    }

    // =====================================
    // 数学工具
    // =====================================

    float distance(
            float x1,
            float y1,
            float x2,
            float y2
    ) {

        return (float) Math.hypot(
                x2 - x1,
                y2 - y1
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

    // =====================================
    // 玩家移动
    // =====================================

    void updatePlayer(float dt) {

        float speed =
                sprinting ? 390 : playerSpeed;

        float oldX = playerX;
        float oldY = playerY;

        playerX += moveX * speed * dt;
        playerY += moveY * speed * dt;

        playerX = clamp(playerX, 30, 2170);
        playerY = clamp(playerY, 30, 1370);

        for (Obstacle o : obstacles) {

            if (
                    playerX > o.x - 40 &&
                    playerX < o.x + o.w + 40 &&
                    playerY > o.y - 40 &&
                    playerY < o.y + o.h + 40
            ) {

                playerX = oldX;
                playerY = oldY;

                break;
            }
        }
    }

    // =====================================
    // 游戏主循环
    // =====================================

    void updateGame() {

        long now =
                System.currentTimeMillis();

        float dt =
                Math.min(
                        0.05f,
                        (now - lastTime) / 1000f
                );

        lastTime = now;

        if (!active || gameFinished) {
            return;
        }

        gameTime += dt;

        updatePlayer(dt);

        updateAI(dt);

        updateBullets(dt);

        updateReload();

        if (firing) {
            shoot();
        }

        damageFlash =
                Math.max(0, damageFlash - dt);

        cameraShake =
                Math.max(0, cameraShake - dt * 25);

        updateCamera();
    }

    // =====================================
    // 摄像机
    // =====================================

    void updateCamera() {

        cameraX = playerX - screenW / 2;
        cameraY = playerY - screenH / 2;

        cameraX = clamp(
                cameraX,
                0,
                Math.max(0, 2200 - screenW)
        );

        cameraY = clamp(
                cameraY,
                0,
                Math.max(0, 1400 - screenH)
        );
    }

    // =====================================
    // 绘制入口
    // =====================================

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        screenW = getWidth();
        screenH = getHeight();

        if (screenW <= 0 || screenH <= 0) {
            return;
        }

        updateGame();

        canvas.save();

        if (cameraShake > 0) {

            float shake = cameraShake;

            canvas.translate(
                    random.nextFloat() * shake - shake / 2,
                    random.nextFloat() * shake - shake / 2
            );
        }

        drawBackground(canvas);

        drawMap(canvas);

        drawBullets(canvas);

        drawFighters(canvas);

        drawPlayer(canvas);

        canvas.restore();

        drawHUD(canvas);

        drawControls(canvas);

        if (damageFlash > 0) {

            p.setColor(
                    Color.argb(
                            (int) (damageFlash * 100),
                            255,
                            0,
                            0
                    )
            );

            canvas.drawRect(
                    0,
                    0,
                    screenW,
                    screenH,
                    p
            );
        }

        if (active && !gameFinished) {

            postInvalidateDelayed(16);
        }
    }

    // =====================================
    // 背景
    // =====================================

    void drawBackground(Canvas c) {

        c.drawColor(
                Color.rgb(17, 37, 29)
        );

        p.setColor(
                Color.argb(25, 255, 255, 255)
        );

        p.setStrokeWidth(1);

        for (
                int x = -100;
                x < screenW + 100;
                x += 65
        ) {

            c.drawLine(
                    x,
                    0,
                    x,
                    screenH,
                    p
            );
        }

        for (
                int y = -100;
                y < screenH + 100;
                y += 65
        ) {

            c.drawLine(
                    0,
                    y,
                    screenW,
                    y,
                    p
            );
        }
    }

    // =====================================
    // 地图
    // =====================================

    void drawMap(Canvas c) {

        for (Obstacle o : obstacles) {

            float x = o.x - cameraX;
            float y = o.y - cameraY;

            p.setColor(
                    Color.rgb(62, 73, 84)
            );

            c.drawRoundRect(
                    x,
                    y,
                    x + o.w,
                    y + o.h,
                    13,
                    13,
                    p
            );

            p.setStyle(Paint.Style.STROKE);

            p.setColor(
                    Color.rgb(120, 137, 148)
            );

            p.setStrokeWidth(5);

            c.drawRoundRect(
                    x,
                    y,
                    x + o.w,
                    y + o.h,
                    13,
                    13,
                    p
            );

            p.setStyle(Paint.Style.FILL);
        }
    }

    // =====================================
    // 子弹
    // =====================================

    void drawBullets(Canvas c) {

        for (Bullet b : bullets) {

            float x = b.x - cameraX;
            float y = b.y - cameraY;

            p.setColor(
                    b.enemy
                            ? Color.rgb(255, 75, 75)
                            : Color.rgb(70, 210, 255)
            );

            c.drawCircle(
                    x,
                    y,
                    b.radius,
                    p
            );

            p.setColor(Color.WHITE);

            c.drawCircle(
                    x,
                    y,
                    5,
                    p
            );
        }
    }

    // =====================================
    // 人物
    // =====================================

    void drawFighters(Canvas c) {

        for (Fighter f : fighters) {

            if (f.dead) {
                continue;
            }

            float x = f.x - cameraX;
            float y = f.y - cameraY;

            if (
                    x < -150 ||
                    x > screenW + 150 ||
                    y < -150 ||
                    y > screenH + 150
            ) {
                continue;
            }

            host.drawCharacter(
                    c,
                    x,
                    y,
                    characterSize,
                    f.enemy,
                    false,
                    f.role,
                    (int) f.hp,
                    50
            );

            drawName(
                    c,
                    f.name,
                    x,
                    y - characterSize,
                    f.enemy
            );
        }
    }

    // =====================================
    // 玩家
    // =====================================

    void drawPlayer(Canvas c) {

        float x = playerX - cameraX;
        float y = playerY - cameraY;

        host.drawCharacter(
                c,
                x,
                y,
                playerCharacterSize,
                false,
                true,
                0,
                playerHP,
                playerArmor
        );

        p.setColor(Color.WHITE);

        p.setTextSize(27);

        p.setFakeBoldText(true);

        c.drawText(
                "YOU",
                x - 27,
                y - 140,
                p
        );

        p.setFakeBoldText(false);
    }

    // =====================================
    // 名称
    // =====================================

    void drawName(
            Canvas c,
            String name,
            float x,
            float y,
            boolean enemy
    ) {

        p.setColor(
                enemy
                        ? Color.rgb(255, 90, 90)
                        : Color.rgb(75, 210, 255)
        );

        p.setTextSize(25);

        p.setFakeBoldText(true);

        float width =
                p.measureText(name);

        c.drawText(
                name,
                x - width / 2,
                y,
                p
        );

        p.setFakeBoldText(false);
    }

    // =====================================
    // HUD
    // =====================================

    void drawHUD(Canvas c) {

        drawPanel(
                c,
                10,
                10,
                260,
                100
        );

        p.setTextSize(29);

        p.setFakeBoldText(true);

        p.setColor(
                Color.rgb(70, 240, 120)
        );

        c.drawText(
                "HP " + playerHP,
                25,
                47,
                p
        );

        p.setColor(
                Color.rgb(70, 200, 255)
        );

        c.drawText(
                "护甲 " + playerArmor,
                25,
                88,
                p
        );

        p.setColor(Color.WHITE);

        p.setTextSize(30);

        c.drawText(
                "BLUE " + blueScore,
                screenW / 2 - 150,
                50,
                p
        );

        p.setColor(
                Color.rgb(255, 90, 90)
        );

        c.drawText(
                "RED " + redScore,
                screenW / 2 + 45,
                50,
                p
        );

        p.setColor(Color.WHITE);

        p.setTextSize(25);

        c.drawText(
                weapon.name,
                20,
                screenH - 25,
                p
        );

        p.setTextSize(27);

        if (weapon.type == MainActivity.KNIFE) {

            c.drawText(
                    "∞",
                    20,
                    screenH - 65,
                    p
            );

        } else {

            c.drawText(
                    reloading
                            ? "换弹中"
                            : ammo + "/" + reserveAmmo,
                    20,
                    screenH - 65,
                    p
            );
        }

        p.setFakeBoldText(false);
    }

    // =====================================
    // 面板
    // =====================================

    void drawPanel(
            Canvas c,
            float x,
            float y,
            float w,
            float h
    ) {

        p.setColor(
                Color.argb(
                        205,
                        12,
                        25,
                        42
                )
        );

        c.drawRoundRect(
                x,
                y,
                x + w,
                y + h,
                16,
                16,
                p
        );
    }

    // =====================================
    // 操作界面
    // =====================================

    void drawControls(Canvas c) {

        // 摇杆

        p.setColor(
                Color.argb(
                        90,
                        170,
                        210,
                        255
                )
        );

        c.drawCircle(
                90,
                screenH - 95,
                75,
                p
        );

        p.setColor(
                Color.argb(
                        180,
                        220,
                        240,
                        255
                )
        );

        c.drawCircle(
                90 + moveX * 45,
                screenH - 95 - moveY * 45,
                30,
                p
        );

        // 右侧按钮

        drawButton(
                c,
                screenW - 120,
                screenH - 110,
                105,
                85,
                "射击",
                Color.rgb(175, 48, 48)
        );

        drawButton(
                c,
                screenW - 120,
                screenH - 215,
                105,
                65,
                "换弹",
                Color.rgb(38, 72, 110)
        );

        drawButton(
                c,
                screenW - 120,
                screenH - 295,
                105,
                65,
                "换枪",
                Color.rgb(38, 72, 110)
        );

        drawButton(
                c,
                screenW - 120,
                screenH - 375,
                105,
                65,
                "冲刺",
                sprinting
                        ? Color.rgb(30, 130, 90)
                        : Color.rgb(38, 72, 110)
        );

        // 准星

        float cx = screenW / 2;
        float cy = screenH / 2;

        p.setColor(Color.WHITE);

        p.setStrokeWidth(4);

        c.drawLine(
                cx - 18,
                cy,
                cx + 18,
                cy,
                p
        );

        c.drawLine(
                cx,
                cy - 18,
                cx,
                cy + 18,
                p
        );

        c.drawCircle(
                cx,
                cy,
                4,
                p
        );
    }

    // =====================================
    // 按钮
    // =====================================

    void drawButton(
            Canvas c,
            float x,
            float y,
            float w,
            float h,
            String name,
            int color
    ) {

        p.setColor(color);

        c.drawRoundRect(
                x,
                y,
                x + w,
                y + h,
                15,
                15,
                p
        );

        p.setColor(Color.WHITE);

        p.setTextSize(25);

        p.setFakeBoldText(true);

        float tw =
                p.measureText(name);

        c.drawText(
                name,
                x + (w - tw) / 2,
                y + h / 2 + 9,
                p
        );

        p.setFakeBoldText(false);
    }

    // =====================================
    // 触摸控制
    // =====================================

    @Override
    public boolean onTouchEvent(MotionEvent e) {

        int action = e.getActionMasked();

        int index = e.getActionIndex();

        if (action == MotionEvent.ACTION_CANCEL) {

            joyPointer = -1;
            aimPointer = -1;
            firePointer = -1;

            moveX = 0;
            moveY = 0;

            firing = false;

            invalidate();

            return true;
        }

        float x = e.getX(index);
        float y = e.getY(index);

        int id = e.getPointerId(index);

        if (!active) {
            return true;
        }

        switch (action) {

            case MotionEvent.ACTION_DOWN:

            case MotionEvent.ACTION_POINTER_DOWN:

                if (
                        x < screenW * 0.30f &&
                        y > screenH * 0.55f
                ) {

                    joyPointer = id;

                    updateJoystick(x, y);
                }

                else if (
                        x > screenW - 130 &&
                        y > screenH - 120
                ) {

                    firePointer = id;

                    firing = true;

                    shoot();
                }

                else if (
                        x > screenW - 130 &&
                        y > screenH - 225 &&
                        y < screenH - 125
                ) {

                    reloadWeapon();
                }

                else if (
                        x > screenW - 130 &&
                        y > screenH - 305 &&
                        y < screenH - 230
                ) {

                    switchWeapon(
                            (currentSlot + 1) % 4
                    );
                }

                else if (
                        x > screenW - 130 &&
                        y > screenH - 385 &&
                        y < screenH - 310
                ) {

                    sprinting = !sprinting;
                }

                else if (x > screenW * 0.30f) {

                    aimPointer = id;

                    lastAimX = x;
                }

                invalidate();

                return true;

            case MotionEvent.ACTION_MOVE:

                for (
                        int i = 0;
                        i < e.getPointerCount();
                        i++
                ) {

                    int pointerId =
                            e.getPointerId(i);

                    float px = e.getX(i);
                    float py = e.getY(i);

                    if (pointerId == joyPointer) {

                        updateJoystick(px, py);
                    }

                    if (pointerId == aimPointer) {

                        float delta =
                                px - lastAimX;

                        lastAimX = px;

                        float angle =
                                delta * 0.006f;

                        float oldX = aimX;
                        float oldY = aimY;

                        aimX =
                                oldX * (float) Math.cos(angle)
                                        - oldY * (float) Math.sin(angle);

                        aimY =
                                oldX * (float) Math.sin(angle)
                                        + oldY * (float) Math.cos(angle);
                    }
                }

                invalidate();

                return true;

            case MotionEvent.ACTION_UP:

            case MotionEvent.ACTION_POINTER_UP:

                if (id == joyPointer) {

                    joyPointer = -1;

                    moveX = 0;
                    moveY = 0;
                }

                if (id == aimPointer) {

                    aimPointer = -1;
                }

                if (id == firePointer) {

                    firePointer = -1;

                    firing = false;
                }

                invalidate();

                return true;
        }

        return true;
    }

    // =====================================
    // 摇杆
    // =====================================

    void updateJoystick(
            float x,
            float y
    ) {

        float cx = 90;
        float cy = screenH - 95;

        float dx = x - cx;
        float dy = y - cy;

        float d =
                (float) Math.hypot(dx, dy);

        if (d > 50) {

            dx = dx / d * 50;
            dy = dy / d * 50;
        }

        moveX = dx / 50;
        moveY = -dy / 50;
    }

    // =====================================
    // 销毁
    // =====================================

    @Override
    protected void onDetachedFromWindow() {

        active = false;

        firing = false;

        moveX = 0;
        moveY = 0;

        joyPointer = -1;
        aimPointer = -1;
        firePointer = -1;

        super.onDetachedFromWindow();
    }
}
