package com.qzking.game;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

public class GameView extends View {

    // QZKING V3.2 GAME ENGINE

    MainActivity host;

    boolean active = true;
    boolean gameFinished = false;

    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Random random = new Random();

    int mode;

    float screenW;
    float screenH;

    long lastTime;

    static final float MAP_W = 2200f;
    static final float MAP_H = 1400f;

    static final float SPAWN_X = 1100f;
    static final float SPAWN_Y = 650f;

    int playerHP = 100;
    int playerArmor;

    int kills = 0;
    int deaths = 0;

    int blueScore = 0;
    int redScore = 0;

    int maxScore = 30;

    float playerX = SPAWN_X;
    float playerY = SPAWN_Y;

    float cameraX;
    float cameraY;

    float playerSpeed = 260f;

    float aimX = 0f;
    float aimY = -1f;

    // 瞄准变量
    float lastAimX = 0f;
    float lastAimY = 0f;

    boolean firing = false;
    boolean sprinting = false;

    float moveX;
    float moveY;

    int currentSlot = 0;

    MainActivity.Weapon weapon;

    int ammo;
    int reserveAmmo;

    int[] slotAmmo = new int[4];
    int[] slotReserve = new int[4];

    boolean reloading = false;

    long reloadEnd;
    long lastShot;

    float damageFlash;
    float gameTime;
    float cameraShake;

    int joyPointer = -1;
    int aimPointer = -1;
    int firePointer = -1;

    float characterSize = 110f;
    float playerCharacterSize = 125f;
    float bulletSize = 14f;

    int enemySerial = 0;

    long respawnProtection = 0;

    // =====================================
    // 人物数据
    // =====================================

    class Fighter {

        float x;
        float y;

        float hp = 100f;
        float armor = 50f;

        float speed;

        float attackTimer;
        float shootTimer;

        float radius = 35f;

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

            shootTimer = 0.5f + random.nextFloat();
        }
    }

    // =====================================
    // 子弹数据
    // =====================================

    class Bullet {

        float x;
        float y;

        float vx;
        float vy;

        float damage;

        float life = 2.5f;

        boolean enemy;
        boolean fromPlayer;

        float radius = bulletSize;

        Bullet(
                float x,
                float y,
                float vx,
                float vy,
                float damage,
                boolean enemy,
                boolean fromPlayer
        ) {

            this.x = x;
            this.y = y;

            this.vx = vx;
            this.vy = vy;

            this.damage = damage;

            this.enemy = enemy;
            this.fromPlayer = fromPlayer;
        }
    }

    // =====================================
    // 障碍物数据
    // =====================================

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

        initMap();
        initPlayer();
        initTeams();
        initWeapon();

        lastTime = SystemClock.uptimeMillis();
    }

    // =====================================
    // HUD刷新
    // =====================================

    void updateHUD() {

        postInvalidateOnAnimation();
    }

    // =====================================
    // 初始化地图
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

        playerX = SPAWN_X;
        playerY = SPAWN_Y;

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
        active = true;

        moveX = 0;
        moveY = 0;

        firing = false;
        sprinting = false;

        aimX = 0;
        aimY = -1;

        lastAimX = 0;
        lastAimY = 0;

        joyPointer = -1;
        aimPointer = -1;
        firePointer = -1;

        cameraX = 0;
        cameraY = 0;

        respawnProtection =
                SystemClock.uptimeMillis() + 1500;
    }

    // =====================================
    // 初始化队伍
    // =====================================

    void initTeams() {

        fighters.clear();
        bullets.clear();

        enemySerial = 0;

        if (
                mode == MainActivity.MODE_TEAM ||
                mode == MainActivity.MODE_ELIMINATION
        ) {

            for (int i = 0; i < 4; i++) {

                float x = 850 + i * 160;
                float y = 700;

                fighters.add(
                        new Fighter(
                                x,
                                y,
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

            spawnEnemy();
        }
    }

    // =====================================
    // 武器初始化
    // =====================================

    void initWeapon() {

        for (int i = 0; i < 4; i++) {

            MainActivity.Weapon w =
                    host.getSlotWeapon(i);

            slotAmmo[i] = w.magazine;

            slotReserve[i] = w.magazine * 3;
        }

        currentSlot = 0;

        weapon = host.getSlotWeapon(0);

        ammo = slotAmmo[0];

        reserveAmmo = slotReserve[0];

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

        slotAmmo[currentSlot] = ammo;

        slotReserve[currentSlot] = reserveAmmo;

        currentSlot = slot;

        weapon = host.getSlotWeapon(slot);

        ammo = slotAmmo[slot];

        reserveAmmo = slotReserve[slot];

        reloading = false;

        reloadEnd = 0;

        updateHUD();
    }

    // =====================================
    // 换弹
    // =====================================

    void reloadWeapon() {

        if (!active || gameFinished) {
            return;
        }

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
                SystemClock.uptimeMillis()
                        + weapon.reloadTime;

        updateHUD();
    }

    void updateReload() {

        if (!reloading) {
            return;
        }

        if (
                SystemClock.uptimeMillis()
                        >= reloadEnd
        ) {

            int needed =
                    weapon.magazine - ammo;

            int count =
                    Math.min(needed, reserveAmmo);

            ammo += count;

            reserveAmmo -= count;

            slotAmmo[currentSlot] = ammo;

            slotReserve[currentSlot] = reserveAmmo;

            reloading = false;

            updateHUD();
        }
    }

    // =====================================
    // 玩家射击
    // =====================================

    void shoot() {

        if (!active || gameFinished) {
            return;
        }

        if (reloading) {
            return;
        }

        long now = SystemClock.uptimeMillis();

        if (now - lastShot < weapon.interval) {
            return;
        }

        if (weapon.type == MainActivity.KNIFE) {

            lastShot = now;

            knifeAttack();

            return;
        }

        if (ammo <= 0) {

            reloadWeapon();

            return;
        }

        lastShot = now;

        ammo--;

        slotAmmo[currentSlot] = ammo;

        float spread =
                weapon.type == MainActivity.SNIPER
                        ? 0.008f
                        : 0.025f;

        float angle =
                (float) Math.atan2(aimY, aimX);

        angle +=
                (random.nextFloat() - 0.5f)
                        * spread;

        float vx =
                (float) Math.cos(angle) * 1050f;

        float vy =
                (float) Math.sin(angle) * 1050f;

        bullets.add(
                new Bullet(
                        playerX + aimX * 40,
                        playerY + aimY * 40,
                        vx,
                        vy,
                        weapon.damage,
                        false,
                        true
                )
        );

        cameraShake = 4f;

        updateHUD();
    }

    // =====================================
    // 近战攻击
    // =====================================

    void knifeAttack() {

        ArrayList<Fighter> targets =
                new ArrayList<>(fighters);

        for (Fighter f : targets) {

            if (gameFinished) {
                break;
            }

            if (f.dead || !f.enemy) {
                continue;
            }

            float d = distance(
                    f.x,
                    f.y,
                    playerX,
                    playerY
            );

            if (
                    d < 130 &&
                    !lineBlocked(
                            playerX,
                            playerY,
                            f.x,
                            f.y
                    )
            ) {

                f.hp -= weapon.damage;

                if (f.hp <= 0) {

                    killEnemy(f, true);
                }
            }
        }

        cameraShake = 3;

        updateHUD();
    }

    // =====================================
    // 击杀处理
    // =====================================

    void killEnemy(Fighter f) {

        killEnemy(f, true);
    }

    void killEnemy(
            Fighter f,
            boolean fromPlayer
    ) {

        if (f.dead || gameFinished) {
            return;
        }

        f.dead = true;

        blueScore++;

        if (fromPlayer) {

            kills++;

            host.totalKills++;

            host.points += 10;

            host.saveGame();
        }

        updateHUD();

        if (mode == MainActivity.MODE_ELIMINATION) {

            boolean enemyAlive = false;

            for (Fighter e : fighters) {

                if (e.enemy && !e.dead) {

                    enemyAlive = true;

                    break;
                }
            }

            if (!enemyAlive) {

                finishGame(true);
            }

        } else if (
                mode != MainActivity.MODE_TRAINING &&
                blueScore >= maxScore
        ) {

            finishGame(true);
        }
    }

    // =====================================
    // 生成敌人
    // =====================================

    void spawnEnemy() {

        float x = 200;
        float y = 200;

        for (int i = 0; i < 40; i++) {

            x = random.nextBoolean()
                    ? 180 + random.nextInt(220)
                    : 1800 + random.nextInt(220);

            y = 120 + random.nextInt(1100);

            if (
                    !blocked(x, y, 40) &&
                    distance(
                            x,
                            y,
                            playerX,
                            playerY
                    ) > 450
            ) {

                break;
            }
        }

        if (blocked(x, y, 40)) {

            x = 200;
            y = 200;
        }

        enemySerial++;

        fighters.add(
                new Fighter(
                        x,
                        y,
                        true,
                        false,
                        "RED-" + enemySerial,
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

        if (d > 750 || d < 1) {
            return;
        }

        if (
                lineBlocked(
                        enemy.x,
                        enemy.y,
                        playerX,
                        playerY
                )
        ) {
            return;
        }

        float vx = dx / d * 550f;
        float vy = dy / d * 550f;

        bullets.add(
                new Bullet(
                        enemy.x,
                        enemy.y,
                        vx,
                        vy,
                        7f,
                        true,
                        false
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

            boolean visible =
                    !lineBlocked(
                            f.x,
                            f.y,
                            playerX,
                            playerY
                    );

            if (d > 220 || !visible) {

                moveFighter(
                        f,
                        dx,
                        dy,
                        dt
                );
            }

            f.shootTimer -= dt;

            if (
                    f.shootTimer <= 0 &&
                    d < 650 &&
                    visible
            ) {

                f.shootTimer =
                        1.2f + random.nextFloat();

                enemyShoot(f);
            }
        }
    }

    // =====================================
    // 蓝队AI
    // =====================================

    void updateAlly(
            Fighter f,
            float dt
    ) {

        Fighter target = null;

        float nearest = Float.MAX_VALUE;

        for (Fighter e : fighters) {

            if (e.dead || !e.enemy) {
                continue;
            }

            float d = distance(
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

        boolean visible =
                !lineBlocked(
                        f.x,
                        f.y,
                        target.x,
                        target.y
                );

        if (nearest > 260 || !visible) {

            moveFighter(
                    f,
                    dx,
                    dy,
                    dt
            );
        }

        f.shootTimer -= dt;

        if (
                f.shootTimer <= 0 &&
                nearest < 600 &&
                nearest > 1 &&
                visible
        ) {

            f.shootTimer = 1.1f;

            float vx = dx / nearest * 650f;
            float vy = dy / nearest * 650f;

            bullets.add(
                    new Bullet(
                            f.x,
                            f.y,
                            vx,
                            vy,
                            15f,
                            false,
                            false
                    )
            );
        }
    }

    // =====================================
    // AI移动与障碍物
    // =====================================

    void moveFighter(
            Fighter f,
            float dx,
            float dy,
            float dt
    ) {

        float d =
                (float) Math.hypot(dx, dy);

        if (d < 1) {
            return;
        }

        float sx = dx / d * f.speed * dt;
        float sy = dy / d * f.speed * dt;

        float oldX = f.x;
        float oldY = f.y;

        float nx = clamp(
                f.x + sx,
                40,
                MAP_W - 40
        );

        if (!blocked(nx, f.y, f.radius)) {

            f.x = nx;
        }

        float ny = clamp(
                f.y + sy,
                40,
                MAP_H - 40
        );

        if (!blocked(f.x, ny, f.radius)) {

            f.y = ny;
        }

        if (
                Math.abs(f.x - oldX) < 0.01f &&
                Math.abs(f.y - oldY) < 0.01f
        ) {

            float side =
                    f.role % 2 == 0 ? 1f : -1f;

            nx = clamp(
                    f.x - sy * side,
                    40,
                    MAP_W - 40
            );

            ny = clamp(
                    f.y + sx * side,
                    40,
                    MAP_H - 40
            );

            if (!blocked(nx, ny, f.radius)) {

                f.x = nx;
                f.y = ny;
            }
        }
    }

    // =====================================
    // 障碍物检测
    // =====================================

    boolean blocked(
            float x,
            float y,
            float radius
    ) {

        for (Obstacle o : obstacles) {

            if (
                    x > o.x - radius &&
                    x < o.x + o.w + radius &&
                    y > o.y - radius &&
                    y < o.y + o.h + radius
            ) {

                return true;
            }
        }

        return false;
    }

    boolean lineBlocked(
            float x1,
            float y1,
            float x2,
            float y2
    ) {

        float d = distance(x1, y1, x2, y2);

        int steps = Math.max(
                1,
                (int) Math.ceil(d / 12f)
        );

        for (int i = 0; i <= steps; i++) {

            float t = i / (float) steps;

            float x = x1 + (x2 - x1) * t;
            float y = y1 + (y2 - y1) * t;

            if (blocked(x, y, 0)) {

                return true;
            }
        }

        return false;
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

            if (gameFinished) {
                break;
            }

            Bullet b = bullets.get(i);

            b.life -= dt;

            if (b.life <= 0) {

                bullets.remove(i);

                continue;
            }

            float dx = b.vx * dt;
            float dy = b.vy * dt;

            int steps = Math.max(
                    1,
                    (int) Math.ceil(
                            Math.hypot(dx, dy) / 10f
                    )
            );

            boolean hit = false;

            for (int s = 0; s < steps; s++) {

                b.x += dx / steps;
                b.y += dy / steps;

                if (
                        b.x < 0 ||
                        b.x > MAP_W ||
                        b.y < 0 ||
                        b.y > MAP_H ||
                        blocked(b.x, b.y, 0)
                ) {

                    hit = true;

                    break;
                }

                if (b.enemy) {

                    float d = distance(
                            b.x,
                            b.y,
                            playerX,
                            playerY
                    );

                    if (d < 48) {

                        damagePlayer(b.damage);

                        hit = true;

                        break;
                    }

                } else {

                    for (Fighter f : fighters) {

                        if (f.dead || !f.enemy) {
                            continue;
                        }

                        float d = distance(
                                b.x,
                                b.y,
                                f.x,
                                f.y
                        );

                        if (d < 48) {

                            f.hp -= b.damage;

                            if (f.hp <= 0) {

                                killEnemy(
                                        f,
                                        b.fromPlayer
                                );
                            }

                            hit = true;

                            break;
                        }
                    }

                    if (hit) {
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
    // 清理死亡敌人
    // =====================================

    void updateRespawn() {

        if (gameFinished) {
            return;
        }

        int removedEnemies = 0;

        for (
                int i = fighters.size() - 1;
                i >= 0;
                i--
        ) {

            Fighter f = fighters.get(i);

            if (f.dead) {

                if (f.enemy) {

                    removedEnemies++;
                }

                fighters.remove(i);
            }
        }

        if (mode != MainActivity.MODE_ELIMINATION) {

            for (int i = 0; i < removedEnemies; i++) {

                spawnEnemy();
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

        if (
                SystemClock.uptimeMillis()
                        < respawnProtection
        ) {
            return;
        }

        float reduction = 0;

        if (playerArmor > 0) {

            reduction = clamp(
                    host.currentArmor().reduction,
                    0,
                    0.95f
            );
        }

        float actual =
                damage * (1 - reduction);

        if (playerArmor > 0) {

            int absorb = Math.min(
                    playerArmor,
                    (int) (actual * 0.65f)
            );

            playerArmor -= absorb;

            actual -= absorb;
        }

        playerHP -=
                (int) Math.ceil(
                        Math.max(0, actual)
                );

        playerHP = Math.max(0, playerHP);

        damageFlash = 0.4f;

        cameraShake = 8f;

        updateHUD();

        if (playerHP <= 0) {

            deaths++;

            redScore++;

            if (
                    mode == MainActivity.MODE_TRAINING ||
                    mode == MainActivity.MODE_TEAM
            ) {

                if (
                        mode == MainActivity.MODE_TEAM &&
                        redScore >= maxScore
                ) {

                    finishGame(false);

                    return;
                }

                playerHP = 100;

                playerArmor =
                        host.currentArmor().durability;

                playerX = SPAWN_X;
                playerY = SPAWN_Y;

                respawnProtection =
                        SystemClock.uptimeMillis() + 2000;

                reloading = false;

                ammo = weapon.magazine;

                slotAmmo[currentSlot] = ammo;

                damageFlash = 0;

                updateCamera();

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

        firing = false;

        moveX = 0;
        moveY = 0;

        if (victory) {

            host.totalWins++;

            host.points += 50;

        } else {

            host.totalLosses++;

            host.points =
                    Math.max(
                            0,
                            host.points - 20
                    );
        }

        host.saveGame();

        post(() -> {

            if (!isAttachedToWindow()) {
                return;
            }

            new android.app.AlertDialog.Builder(host)

                    .setTitle(
                            victory
                                    ? "任务胜利"
                                    : "任务失败"
                    )

                    .setMessage(
                            "击杀：" + kills +
                            "\n死亡：" + deaths +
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

                                initPlayer();

                                initTeams();

                                initWeapon();

                                lastTime =
                                        SystemClock.uptimeMillis();

                                updateHUD();
                            }
                    )

                    .setOnCancelListener(
                            d -> host.showMenu()
                    )

                    .show();
        });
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
                sprinting ? 390f : playerSpeed;

        float nx = clamp(
                playerX + moveX * speed * dt,
                40,
                MAP_W - 40
        );

        if (!blocked(nx, playerY, 40)) {

            playerX = nx;
        }

        float ny = clamp(
                playerY + moveY * speed * dt,
                40,
                MAP_H - 40
        );

        if (!blocked(playerX, ny, 40)) {

            playerY = ny;
        }
    }

    // =====================================
    // 游戏主循环
    // =====================================

    void updateGame() {

        long now = SystemClock.uptimeMillis();

        float dt = clamp(
                (now - lastTime) / 1000f,
                0,
                0.05f
        );

        lastTime = now;

        if (!active || gameFinished) {
            return;
        }

        gameTime += dt;

        updatePlayer(dt);

        updateAI(dt);

        updateBullets(dt);

        if (gameFinished) {
            return;
        }

        updateRespawn();

        updateReload();

        if (firing) {

            shoot();
        }

        damageFlash =
                Math.max(
                        0,
                        damageFlash - dt
                );

        cameraShake =
                Math.max(
                        0,
                        cameraShake - dt * 25
                );

        updateCamera();
    }

    // =====================================
    // 摄像机
    // =====================================

    void updateCamera() {

        cameraX =
                playerX - screenW / 2;

        cameraY =
                playerY - screenH / 2;

        cameraX = clamp(
                cameraX,
                0,
                Math.max(0, MAP_W - screenW)
        );

        cameraY = clamp(
                cameraY,
                0,
                Math.max(0, MAP_H - screenH)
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

            canvas.translate(
                    random.nextFloat() * cameraShake
                            - cameraShake / 2,
                    random.nextFloat() * cameraShake
                            - cameraShake / 2
            );
        }

        drawBackground(canvas);

        drawMap(canvas);

        drawBullets(canvas);

        drawFighters(canvas);

        drawPlayer(canvas);

        drawAim(canvas);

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

            postInvalidateOnAnimation();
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

        float offsetX = cameraX % 65;
        float offsetY = cameraY % 65;

        for (
                float x = -offsetX;
                x < screenW;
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
                float y = -offsetY;
                y < screenH;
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
    // 地图绘制
    // =====================================

    void drawMap(Canvas c) {

        for (Obstacle o : obstacles) {

            float x = o.x - cameraX;
            float y = o.y - cameraY;

            p.setStyle(Paint.Style.FILL);

            p.setColor(
                    Color.argb(100, 0, 0, 0)
            );

            c.drawRoundRect(
                    x + 8,
                    y + 10,
                    x + o.w + 8,
                    y + o.h + 10,
                    13,
                    13,
                    p
            );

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
    // 子弹绘制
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

            p.setStrokeWidth(6);

            c.drawLine(
                    x - b.vx * 0.025f,
                    y - b.vy * 0.025f,
                    x,
                    y,
                    p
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
    // AI人物绘制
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
                    (int) f.armor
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
    // 玩家绘制
    // =====================================

    void drawPlayer(Canvas c) {

        float x = playerX - cameraX;
        float y = playerY - cameraY;

        if (
                SystemClock.uptimeMillis()
                        < respawnProtection
        ) {

            p.setColor(
                    Color.argb(
                            75,
                            60,
                            200,
                            255
                    )
            );

            c.drawCircle(
                    x,
                    y,
                    70,
                    p
            );
        }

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

        p.setColor(Color.YELLOW);

        p.setTextSize(27);

        p.setFakeBoldText(true);

        c.drawText(
                "YOU",
                x - p.measureText("YOU") / 2,
                y - 140,
                p
        );

        p.setFakeBoldText(false);
    }

    // =====================================
    // 瞄准方向
    // =====================================

    void drawAim(Canvas c) {

        float x = playerX - cameraX;
        float y = playerY - cameraY;

        p.setColor(
                Color.argb(
                        110,
                        255,
                        255,
                        255
                )
        );

        p.setStrokeWidth(3);

        c.drawLine(
                x + aimX * 65,
                y + aimY * 65,
                x + aimX * 180,
                y + aimY * 180,
                p
        );

        float cx = x + aimX * 180;
        float cy = y + aimY * 180;

        p.setColor(Color.WHITE);

        p.setStrokeWidth(3);

        c.drawLine(
                cx - 13,
                cy,
                cx + 13,
                cy,
                p
        );

        c.drawLine(
                cx,
                cy - 13,
                cx,
                cy + 13,
                p
        );
    }

    // =====================================
    // 名称标签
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
    // HUD界面
    // =====================================

    void drawHUD(Canvas c) {

        drawPanel(
                c,
                10,
                10,
                260,
                110
        );

        p.setTextSize(29);

        p.setFakeBoldText(true);

        p.setColor(
                Color.rgb(70, 240, 120)
        );

        c.drawText(
                "HP " + playerHP,
                25,
                45,
                p
        );

        p.setColor(
                Color.rgb(70, 200, 255)
        );

        c.drawText(
                "护甲 " + playerArmor,
                25,
                82,
                p
        );

        p.setColor(
                Color.rgb(40, 55, 65)
        );

        c.drawRect(
                25,
                94,
                250,
                105,
                p
        );

        p.setColor(
                Color.rgb(65, 230, 110)
        );

        c.drawRect(
                25,
                94,
                25 + 225 * playerHP / 100f,
                105,
                p
        );

        drawPanel(
                c,
                screenW / 2 - 200,
                10,
                400,
                95
        );

        p.setColor(
                Color.rgb(70, 200, 255)
        );

        p.setTextSize(30);

        c.drawText(
                "BLUE " + blueScore,
                screenW / 2 - 175,
                48,
                p
        );

        p.setColor(
                Color.rgb(255, 90, 90)
        );

        c.drawText(
                "RED " + redScore,
                screenW / 2 + 45,
                48,
                p
        );

        int minutes = (int) gameTime / 60;

        int seconds = (int) gameTime % 60;

        String time =
                minutes + ":" +
                        (seconds < 10 ? "0" : "") +
                        seconds;

        p.setColor(Color.WHITE);

        p.setTextSize(22);

        c.drawText(
                time,
                screenW / 2
                        - p.measureText(time) / 2,
                85,
                p
        );

        p.setTextSize(24);

        c.drawText(
                "击杀 " + kills +
                        "  死亡 " + deaths,
                20,
                150,
                p
        );

        float panelX = screenW / 2 - 165;

        drawPanel(
                c,
                panelX,
                screenH - 100,
                330,
                85
        );

        p.setColor(Color.WHITE);

        p.setTextSize(25);

        String weaponName = weapon.name;

        c.drawText(
                weaponName,
                screenW / 2
                        - p.measureText(weaponName) / 2,
                screenH - 30,
                p
        );

        p.setTextSize(29);

        String ammoText;

        if (weapon.type == MainActivity.KNIFE) {

            ammoText = "∞";

        } else if (reloading) {

            ammoText = "换弹中";

        } else {

            ammoText = ammo + "/" + reserveAmmo;
        }

        c.drawText(
                ammoText,
                screenW / 2
                        - p.measureText(ammoText) / 2,
                screenH - 65,
                p
        );

        p.setFakeBoldText(false);
    }

    // =====================================
    // 半透明面板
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
                screenH - 95 + moveY * 45,
                30,
                p
        );

        drawButton(
                c,
                screenW - 120,
                screenH - 110,
                105,
                85,
                weapon.type == MainActivity.KNIFE
                        ? "攻击"
                        : "射击",
                firing
                        ? Color.rgb(230, 65, 65)
                        : Color.rgb(175, 48, 48)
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

        String[] names = {
                "步枪",
                "狙击",
                "手枪",
                "刀"
        };

        for (int i = 0; i < 4; i++) {

            float x =
                    screenW - 330 + i * 80;

            drawButton(
                    c,
                    x,
                    15,
                    74,
                    60,
                    names[i],
                    currentSlot == i
                            ? Color.rgb(20, 145, 210)
                            : Color.rgb(38, 72, 110)
            );
        }
    }

    // =====================================
    // 按钮绘制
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
    // 按钮区域检测
    // =====================================

    boolean inside(
            float x,
            float y,
            float bx,
            float by,
            float bw,
            float bh
    ) {

        return
                x >= bx &&
                x <= bx + bw &&
                y >= by &&
                y <= by + bh;
    }

    // =====================================
    // 触摸控制
    // =====================================

    @Override
    public boolean onTouchEvent(MotionEvent e) {

        int action = e.getActionMasked();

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

        if (!active || gameFinished) {

            return true;
        }

        int index = e.getActionIndex();

        float x = e.getX(index);
        float y = e.getY(index);

        int id = e.getPointerId(index);

        switch (action) {

            case MotionEvent.ACTION_DOWN:

            case MotionEvent.ACTION_POINTER_DOWN:

                // 快速切换武器

                for (int i = 0; i < 4; i++) {

                    if (
                            inside(
                                    x,
                                    y,
                                    screenW - 330 + i * 80,
                                    15,
                                    74,
                                    60
                            )
                    ) {

                        switchWeapon(i);

                        return true;
                    }
                }

                // 左侧摇杆

                if (
                        x < screenW * 0.30f &&
                        y > screenH * 0.55f &&
                        joyPointer == -1
                ) {

                    joyPointer = id;

                    updateJoystick(x, y);
                }

                // 射击

                else if (
                        inside(
                                x,
                                y,
                                screenW - 120,
                                screenH - 110,
                                105,
                                85
                        )
                ) {

                    if (firePointer == -1) {

                        firePointer = id;

                        firing = true;

                        shoot();
                    }
                }

                // 换弹

                else if (
                        inside(
                                x,
                                y,
                                screenW - 120,
                                screenH - 215,
                                105,
                                65
                        )
                ) {

                    reloadWeapon();
                }

                // 换枪

                else if (
                        inside(
                                x,
                                y,
                                screenW - 120,
                                screenH - 295,
                                105,
                                65
                        )
                ) {

                    switchWeapon(
                            (currentSlot + 1) % 4
                    );
                }

                // 冲刺

                else if (
                        inside(
                                x,
                                y,
                                screenW - 120,
                                screenH - 375,
                                105,
                                65
                        )
                ) {

                    sprinting = !sprinting;
                }

                // 瞄准

                else if (aimPointer == -1) {

                    aimPointer = id;

                    lastAimX = x;

                    lastAimY = y;

                    updateAim(x, y);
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

                        lastAimX = px;

                        lastAimY = py;

                        updateAim(px, py);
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
    // 瞄准更新
    // =====================================

    void updateAim(float x, float y) {

        float playerScreenX =
                playerX - cameraX;

        float playerScreenY =
                playerY - cameraY;

        float dx = x - playerScreenX;

        float dy = y - playerScreenY;

        float d =
                (float) Math.hypot(dx, dy);

        if (d > 10) {

            aimX = dx / d;

            aimY = dy / d;
        }
    }

    // =====================================
    // 摇杆更新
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

        if (d < 5) {

            moveX = 0;

            moveY = 0;

            return;
        }

        moveX = dx / 50;

        moveY = dy / 50;
    }

    // =====================================
    // 窗口销毁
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
