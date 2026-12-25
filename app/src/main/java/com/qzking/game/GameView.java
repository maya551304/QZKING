package com.qzking.game;

import android.app.AlertDialog;
import android.graphics.*;
import android.opengl.GLSurfaceView;
import android.opengl.GLU;
import android.os.SystemClock;
import android.view.*;
import android.widget.FrameLayout;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Random;
import java.util.Locale;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class GameView extends FrameLayout {

    static final String VERSION = "V4.0";

    final MainActivity host;
    final int mode;

    volatile boolean active = true;

    final Object lock = new Object();

    final Random random = new Random();

    final GLSurfaceView surface;
    final HUD hud;

    final ArrayList<Bot> bots = new ArrayList<>();
    final ArrayList<Wall> walls = new ArrayList<>();
    final ArrayList<Effect> effects = new ArrayList<>();

    static final float MAP_SIZE = 80f;

    float playerX = 40;
    float playerZ = 65;
    float playerY = 0;

    float yaw = 180;
    float pitch = 0;

    float moveX = 0;
    float moveY = 0;

    float verticalSpeed = 0;

    boolean grounded = true;
    boolean firing = false;
    boolean sprinting = false;
    boolean aiming = false;

    int playerHP = 100;
    int playerArmor;

    int kills = 0;
    int deaths = 0;

    int blueScore = 0;
    int redScore = 0;

    int blueRounds = 0;
    int redRounds = 0;

    int round = 1;

    int currentSlot = 0;

    boolean gameFinished = false;
    boolean playerDead = false;

    long respawnAt = 0;

    long lastTime;
    long startTime;

    float recoil = 0;
    float muzzleFlash = 0;
    float damageFlash = 0;
    float walkTime = 0;

    final MainActivity.Weapon[] weapons =
            new MainActivity.Weapon[4];

    final int[] ammo = new int[4];
    final int[] reserve = new int[4];

    final long[] reloadUntil = new long[4];
    final long[] lastShot = new long[4];

    // =============================
    // 地图障碍物
    // =============================

    class Wall {

        float x, z, w, d, h;
        int color;

        Wall(float x, float z,
             float w, float d,
             float h, int color) {

            this.x = x;
            this.z = z;
            this.w = w;
            this.d = d;
            this.h = h;
            this.color = color;
        }
    }

    // =============================
    // AI角色
    // =============================

    class Bot {

        float x, z;
        float angle;

        float hp = 100;

        float speed;

        float attackTimer;
        float phase;

        boolean enemy;
        boolean dead;

        int role;

        long respawnAt;

        Bot(boolean enemy, int role) {

            this.enemy = enemy;
            this.role = role;

            speed = 2.1f + random.nextFloat();

            phase = random.nextFloat() * 6.28f;

            resetBot(this);
        }
    }

    // =============================
    // 射击视觉效果
    // =============================

    class Effect {

        float x, y, z;
        float tx, ty, tz;

        float life = 0.10f;

        boolean enemy;

        Effect(float x, float y, float z,
               float tx, float ty, float tz,
               boolean enemy) {

            this.x = x;
            this.y = y;
            this.z = z;

            this.tx = tx;
            this.ty = ty;
            this.tz = tz;

            this.enemy = enemy;
        }
    }

    // =============================
    // 初始化
    // =============================

    public GameView(MainActivity activity,
                    int gameMode) {

        super(activity);

        host = activity;
        mode = gameMode;

        setBackgroundColor(Color.BLACK);

        initMap();

        resetMatch();

        surface = new GLSurfaceView(activity);

        surface.setEGLContextClientVersion(1);

        surface.setRenderer(new WorldRenderer());

        surface.setRenderMode(
                GLSurfaceView.RENDERMODE_CONTINUOUSLY
        );

        addView(surface,
                new LayoutParams(-1, -1));

        hud = new HUD();

        addView(hud,
                new LayoutParams(-1, -1));

        setFocusable(true);
    }

    boolean training() {

        return mode == MainActivity.MODE_TRAINING;
    }

    boolean elimination() {

        return mode == MainActivity.MODE_ELIMINATION;
    }

    boolean teamMode() {

        return mode != MainActivity.MODE_SOLO
                && !training();
    }

    int forcedSlot() {

        if (mode == MainActivity.MODE_SNIPER)
            return 1;

        if (mode == MainActivity.MODE_PISTOL)
            return 2;

        if (mode == MainActivity.MODE_KNIFE)
            return 3;

        return -1;
    }

    void initMap() {

        walls.clear();

        walls.add(new Wall(
                15, 15, 12, 10, 7,
                0xFF77838C));

        walls.add(new Wall(
                55, 15, 12, 10, 7,
                0xFF9A8A76));

        walls.add(new Wall(
                15, 45, 11, 10, 5,
                0xFF75898B));

        walls.add(new Wall(
                55, 45, 11, 10, 5,
                0xFF898D96));

        walls.add(new Wall(
                35, 33, 10, 8, 4,
                0xFF556A7A));

        walls.add(new Wall(
                7, 31, 5, 12, 3,
                0xFF956446));

        walls.add(new Wall(
                68, 31, 5, 12, 3,
                0xFF426F91));

        walls.add(new Wall(
                25, 58, 7, 3, 2,
                0xFF777777));

        walls.add(new Wall(
                48, 58, 7, 3, 2,
                0xFF777777));

        walls.add(new Wall(
                27, 8, 7, 3, 2,
                0xFF777777));

        walls.add(new Wall(
                46, 8, 7, 3, 2,
                0xFF777777));
    }

    void resetMatch() {

        kills = 0;
        deaths = 0;

        blueScore = 0;
        redScore = 0;

        blueRounds = 0;
        redRounds = 0;

        round = 1;

        gameFinished = false;
        active = true;

        startTime = SystemClock.uptimeMillis();
        lastTime = startTime;

        resetRound();
    }

    void resetRound() {

        resetPlayer();

        bots.clear();
        effects.clear();

        if (teamMode()) {

            for (int i = 0; i < 4; i++) {

                bots.add(new Bot(false, i));
            }
        }

        int count = training() ? 8 : 5;

        for (int i = 0; i < count; i++) {

            bots.add(new Bot(true, i % 5));
        }
    }

    void resetPlayer() {

        playerX = 40;
        playerZ = 70;
        playerY = 0;

        yaw = 180;
        pitch = 0;

        playerHP = 100;

        playerArmor =
                host.currentArmor().durability;

        grounded = true;
        verticalSpeed = 0;

        playerDead = false;

        firing = false;
        sprinting = false;
        aiming = false;

        moveX = 0;
        moveY = 0;

        for (int i = 0; i < 4; i++) {

            weapons[i] = host.getSlotWeapon(i);

            ammo[i] = weapons[i].magazine;

            reserve[i] =
                    weapons[i].magazine * 4;

            reloadUntil[i] = 0;
            lastShot[i] = 0;
        }

        currentSlot =
                forcedSlot() >= 0
                        ? forcedSlot() : 0;
    }

    void resetBot(Bot b) {

        for (int i = 0; i < 100; i++) {

            float x = 8 + random.nextFloat() * 64;

            float z = b.enemy
                    ? 5 + random.nextFloat() * 8
                    : 64 + random.nextFloat() * 10;

            if (!blocked(x, z, 0.7f)) {

                b.x = x;
                b.z = z;

                break;
            }
        }

        b.hp = 100;
        b.dead = false;

        b.attackTimer =
                1 + random.nextFloat();

        b.angle = b.enemy ? 0 : 180;
    }

    // =============================
    // 碰撞检测
    // =============================

    boolean blocked(float x, float z,
                    float radius) {

        if (x < radius + 1 ||
                z < radius + 1 ||
                x > MAP_SIZE - radius - 1 ||
                z > MAP_SIZE - radius - 1) {

            return true;
        }

        for (Wall w : walls) {

            if (x > w.x - radius &&
                    x < w.x + w.w + radius &&
                    z > w.z - radius &&
                    z < w.z + w.d + radius) {

                return true;
            }
        }

        return false;
    }

    boolean visible(float x1, float z1,
                    float x2, float z2) {

        float dx = x2 - x1;
        float dz = z2 - z1;

        float length =
                (float) Math.hypot(dx, dz);

        int steps = Math.max(
                1, (int) (length / 0.3f));

        for (int i = 1; i < steps; i++) {

            float t = i / (float) steps;

            if (blocked(
                    x1 + dx * t,
                    z1 + dz * t,
                    0.05f)) {

                return false;
            }
        }

        return true;
    }

    float distance(float x1, float z1,
                   float x2, float z2) {

        return (float) Math.hypot(
                x2 - x1, z2 - z1);
    }

    float clamp(float v, float a, float b) {

        return Math.max(a, Math.min(b, v));
    }

    // =============================
    // 玩家移动
    // =============================

    void updatePlayer(float dt) {

        if (playerDead) {

            if (!elimination() &&
                    SystemClock.uptimeMillis()
                            >= respawnAt) {

                resetPlayer();
            }

            return;
        }

        float speed = sprinting ? 7.5f : 4.8f;

        if (aiming) speed *= 0.55f;

        float rad =
                (float) Math.toRadians(yaw);

        float forwardX = (float) Math.sin(rad);
        float forwardZ = (float) Math.cos(rad);

        float rightX = -forwardZ;
        float rightZ = forwardX;

        float dx =
                (forwardX * moveY +
                        rightX * moveX)
                        * speed * dt;

        float dz =
                (forwardZ * moveY +
                        rightZ * moveX)
                        * speed * dt;

        if (!blocked(
                playerX + dx, playerZ, 0.55f)) {

            playerX += dx;
        }

        if (!blocked(
                playerX, playerZ + dz, 0.55f)) {

            playerZ += dz;
        }

        if (Math.abs(moveX) +
                Math.abs(moveY) > 0.1f) {

            walkTime += dt *
                    (sprinting ? 14 : 9);
        }

        if (!grounded) {

            verticalSpeed -= 12f * dt;

            playerY += verticalSpeed * dt;

            if (playerY <= 0) {

                playerY = 0;
                grounded = true;
                verticalSpeed = 0;
            }
        }
    }

    void jump() {

        if (grounded && !playerDead) {

            grounded = false;

            verticalSpeed = 5.2f;
        }
    }

    // =============================
    // 武器系统
    // =============================

    void switchWeapon(int slot) {

        if (slot < 0 || slot > 3) return;

        if (forcedSlot() >= 0 &&
                forcedSlot() != slot) return;

        currentSlot = slot;

        aiming = false;
        recoil = 0;
    }

    void reload() {

        int s = currentSlot;

        MainActivity.Weapon w = weapons[s];

        if (w.type == MainActivity.KNIFE)
            return;

        if (reloadUntil[s] != 0 ||
                ammo[s] >= w.magazine ||
                reserve[s] <= 0) {

            return;
        }

        reloadUntil[s] =
                SystemClock.uptimeMillis()
                        + w.reloadTime;
    }

    void updateReload(long now) {

        for (int i = 0; i < 4; i++) {

            if (reloadUntil[i] != 0 &&
                    now >= reloadUntil[i]) {

                int needed =
                        weapons[i].magazine - ammo[i];

                int amount =
                        Math.min(needed, reserve[i]);

                ammo[i] += amount;
                reserve[i] -= amount;

                reloadUntil[i] = 0;
            }
        }
    }

    void shoot(long now) {

        if (playerDead || gameFinished)
            return;

        int s = currentSlot;

        MainActivity.Weapon w = weapons[s];

        if (reloadUntil[s] != 0)
            return;

        if (now - lastShot[s] < w.interval)
            return;

        boolean knife =
                w.type == MainActivity.KNIFE;

        if (!knife && ammo[s] <= 0) {

            reload();
            return;
        }

        lastShot[s] = now;

        if (!knife) ammo[s]--;

        recoil = knife ? 0.1f : 0.15f;

        muzzleFlash = knife ? 0 : 0.08f;

        float rad =
                (float) Math.toRadians(yaw);

        float dx = (float) Math.sin(rad);
        float dz = (float) Math.cos(rad);

        float range = knife ? 2.4f :
                Math.min(75, w.range / 12f);

        float eyeY = playerY + 1.65f;

        float vertical =
                (float) Math.tan(
                        Math.toRadians(pitch));

        Bot target = null;

        float best = range;

        for (Bot b : bots) {

            if (!b.enemy || b.dead)
                continue;

            float bx = b.x - playerX;
            float bz = b.z - playerZ;

            float along = bx * dx + bz * dz;

            if (along <= 0 || along > best)
                continue;

            float side = Math.abs(
                    bx * dz - bz * dx);

            float hitY =
                    eyeY + vertical * along;

            if (side < (knife ? 1.1f : 0.65f)
                    && (knife ||
                    (hitY > 0 && hitY < 2.2f))
                    && visible(playerX, playerZ,
                    b.x, b.z)) {

                best = along;

                target = b;
            }
        }

        float endX = playerX;
        float endZ = playerZ;
        float endY = eyeY;

        for (float d = 0.3f;
             d <= best;
             d += 0.3f) {

            float x = playerX + dx * d;
            float z = playerZ + dz * d;

            if (blocked(x, z, 0.05f))
                break;

            endX = x;
            endZ = z;
            endY = eyeY + vertical * d;
        }

        if (!knife) {

            effects.add(new Effect(
                    playerX + dx,
                    eyeY - 0.2f,
                    playerZ + dz,
                    endX, endY, endZ,
                    false));
        }

        if (target != null) {

            target.hp -= w.damage;

            if (target.hp <= 0) {

                killBot(target, true);
            }
        }

        if (!knife && ammo[s] == 0) {

            reload();
        }
    }

    // =============================
    // AI系统
    // =============================

    void updateBots(float dt, long now) {

        for (Bot b : bots) {

            if (b.dead) {

                if (!elimination() &&
                        now >= b.respawnAt) {

                    resetBot(b);
                }

                continue;
            }

            Bot target = null;

            boolean targetPlayer = false;

            float tx = 0;
            float tz = 0;

            float nearest = 9999;

            if (b.enemy && !playerDead) {

                nearest = distance(
                        b.x, b.z,
                        playerX, playerZ);

                tx = playerX;
                tz = playerZ;

                targetPlayer = true;
            }

            for (Bot other : bots) {

                if (other == b ||
                        other.dead ||
                        other.enemy == b.enemy) {

                    continue;
                }

                float d = distance(
                        b.x, b.z,
                        other.x, other.z);

                if (d < nearest) {

                    nearest = d;

                    target = other;

                    targetPlayer = false;

                    tx = other.x;
                    tz = other.z;
                }
            }

            if (nearest >= 9999)
                continue;

            float dx = tx - b.x;
            float dz = tz - b.z;

            float d = Math.max(
                    0.01f, nearest);

            dx /= d;
            dz /= d;

            b.angle = (float) Math.toDegrees(
                    Math.atan2(dx, dz));

            boolean canSee =
                    visible(b.x, b.z, tx, tz);

            boolean melee =
                    mode == MainActivity.MODE_KNIFE
                            || b.role == 4;

            float desired =
                    melee ? 1.5f :
                            b.role == 1 ? 20f : 10f;

            float mx = 0;
            float mz = 0;

            if (nearest > desired || !canSee) {

                mx = dx;
                mz = dz;

            } else if (!melee) {

                b.phase += dt;

                mx = dz *
                        (float) Math.sin(b.phase)
                        * 0.45f;

                mz = -dx *
                        (float) Math.sin(b.phase)
                        * 0.45f;
            }

            // 避免AI互相重叠

            for (Bot other : bots) {

                if (other == b || other.dead)
                    continue;

                float gap = distance(
                        b.x, b.z,
                        other.x, other.z);

                if (gap < 1.5f &&
                        gap > 0.01f) {

                    mx += (b.x - other.x)
                            / gap * 0.8f;

                    mz += (b.z - other.z)
                            / gap * 0.8f;
                }
            }

            float speed = b.speed;

            if (b.role == 4) speed *= 1.3f;

            float nx = b.x + mx * speed * dt;
            float nz = b.z + mz * speed * dt;

            if (!blocked(nx, b.z, 0.6f)) {

                b.x = nx;
            }

            if (!blocked(b.x, nz, 0.6f)) {

                b.z = nz;
            }

            // 障碍物旁尝试侧向移动

            if (blocked(nx, nz, 0.6f)) {

                float sideX =
                        b.x + dz * speed * dt;

                float sideZ =
                        b.z - dx * speed * dt;

                if (!blocked(
                        sideX, sideZ, 0.6f)) {

                    b.x = sideX;
                    b.z = sideZ;
                }
            }

            b.attackTimer -= dt;

            float attackRange =
                    melee ? 2.2f :
                            b.role == 1 ? 45 : 28;

            if (b.attackTimer <= 0 &&
                    nearest < attackRange &&
                    canSee) {

                b.attackTimer =
                        0.9f + random.nextFloat();

                float accuracy =
                        0.48f +
                                host.selectedTier * 0.12f;

                if (!melee) {

                    effects.add(new Effect(
                            b.x, 1.4f, b.z,
                            tx, 1.3f, tz,
                            b.enemy));
                }

                if (random.nextFloat() < accuracy
                        || melee) {

                    float damage =
                            melee ? 18 :
                                    7 + host.selectedTier * 3;

                    if (targetPlayer) {

                        damagePlayer(damage);

                    } else if (target != null &&
                            !target.dead) {

                        target.hp -= damage;

                        if (target.hp <= 0) {

                            killBot(target, false);
                        }
                    }
                }
            }
        }
    }

    // =============================
    // 击杀及复活
    // =============================

    void killBot(Bot b, boolean byPlayer) {

        if (b.dead) return;

        b.dead = true;

        b.respawnAt =
                SystemClock.uptimeMillis() + 2500;

        if (b.enemy) {

            blueScore++;

            if (byPlayer) {

                kills++;

                if (!training()) {

                    host.totalKills++;
                    host.points += 10;
                }
            }

        } else {

            redScore++;
        }
    }

    void damagePlayer(float damage) {

        if (playerDead || gameFinished)
            return;

        float reduction =
                playerArmor > 0
                        ? host.currentArmor().reduction
                        : 0;

        float actual =
                damage * (1 - reduction);

        int absorb = Math.min(
                playerArmor,
                (int) (actual * 0.6f));

        playerArmor -= absorb;

        actual -= absorb;

        playerHP = Math.max(
                0, playerHP -
                        (int) Math.ceil(actual));

        damageFlash = 0.3f;

        if (playerHP <= 0) {

            deaths++;
            redScore++;

            playerDead = true;

            firing = false;

            respawnAt =
                    SystemClock.uptimeMillis() + 3000;

            if (mode == MainActivity.MODE_SOLO) {

                finishGame(false);
            }
        }
    }

    void checkMatch() {

        if (training() || gameFinished)
            return;

        if (elimination()) {

            int blueAlive = playerDead ? 0 : 1;
            int redAlive = 0;

            for (Bot b : bots) {

                if (b.dead) continue;

                if (b.enemy) redAlive++;
                else blueAlive++;
            }

            if (blueAlive == 0 || redAlive == 0) {

                if (redAlive == 0) blueRounds++;
                else redRounds++;

                if (blueRounds >= 3) {

                    finishGame(true);

                } else if (redRounds >= 3) {

                    finishGame(false);

                } else {

                    round++;

                    resetRound();
                }
            }

        } else {

            if (blueScore >= 30)
                finishGame(true);

            else if (redScore >= 30)
                finishGame(false);
        }
    }

    void finishGame(boolean victory) {

        if (gameFinished) return;

        gameFinished = true;
        active = false;

        firing = false;

        post(() -> {

            if (victory) {

                host.totalWins++;
                host.points += 50;

            } else {

                host.totalLosses++;

                host.points =
                        Math.max(0, host.points - 20);
            }

            host.saveGame();

            new AlertDialog.Builder(host)

                    .setTitle(victory
                            ? "战斗胜利"
                            : "战斗失败")

                    .setMessage(
                            "击杀：" + kills +
                            "\n死亡：" + deaths +
                            "\n蓝队：" + blueScore +
                            "\n红队：" + redScore +
                            "\n段位：" + host.rankName() +
                            "\n积分：" + host.points)

                    .setPositiveButton(
                            "返回大厅",
                            (d, w) -> host.showMenu())

                    .setNegativeButton(
                            "重新开始",
                            (d, w) -> {

                                synchronized (lock) {

                                    resetMatch();
                                }
                            })

                    .setOnCancelListener(
                            d -> host.showMenu())

                    .show();
        });
    }

    // =============================
    // 主循环
    // =============================

    void update() {

        long now =
                SystemClock.uptimeMillis();

        float dt = clamp(
                (now - lastTime) / 1000f,
                0, 0.05f);

        lastTime = now;

        if (!active || gameFinished)
            return;

        updatePlayer(dt);

        updateReload(now);

        updateBots(dt, now);

        if (firing) shoot(now);

        recoil = Math.max(
                0, recoil - dt * 1.6f);

        muzzleFlash = Math.max(
                0, muzzleFlash - dt);

        damageFlash = Math.max(
                0, damageFlash - dt);

        for (int i = effects.size() - 1;
             i >= 0; i--) {

            Effect e = effects.get(i);

            e.life -= dt;

            if (e.life <= 0) {

                effects.remove(i);
            }
        }

        checkMatch();
    }

    // =============================
    // OpenGL 3D渲染器
    // =============================

    class WorldRenderer
            implements GLSurfaceView.Renderer {

        int width;
        int height;

        final FloatBuffer cube;

        final FloatBuffer lineBuffer;

        WorldRenderer() {

            float[] vertices = {

                -0.5f,-0.5f, 0.5f,
                 0.5f,-0.5f, 0.5f,
                -0.5f, 0.5f, 0.5f,
                 0.5f, 0.5f, 0.5f,

                 0.5f,-0.5f,-0.5f,
                -0.5f,-0.5f,-0.5f,
                 0.5f, 0.5f,-0.5f,
                -0.5f, 0.5f,-0.5f,

                -0.5f,-0.5f,-0.5f,
                -0.5f,-0.5f, 0.5f,
                -0.5f, 0.5f,-0.5f,
                -0.5f, 0.5f, 0.5f,

                 0.5f,-0.5f, 0.5f,
                 0.5f,-0.5f,-0.5f,
                 0.5f, 0.5f, 0.5f,
                 0.5f, 0.5f,-0.5f,

                -0.5f, 0.5f, 0.5f,
                 0.5f, 0.5f, 0.5f,
                -0.5f, 0.5f,-0.5f,
                 0.5f, 0.5f,-0.5f,

                -0.5f,-0.5f,-0.5f,
                 0.5f,-0.5f,-0.5f,
                -0.5f,-0.5f, 0.5f,
                 0.5f,-0.5f, 0.5f
            };

            cube = ByteBuffer
                    .allocateDirect(vertices.length * 4)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer();

            cube.put(vertices).position(0);

            lineBuffer = ByteBuffer
                    .allocateDirect(24)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer();
        }

        @Override
        public void onSurfaceCreated(
                GL10 gl, EGLConfig config) {

            gl.glClearColor(
                    0.46f, 0.66f, 0.82f, 1);

            gl.glEnable(GL10.GL_DEPTH_TEST);

            gl.glDepthFunc(GL10.GL_LEQUAL);

            gl.glEnableClientState(
                    GL10.GL_VERTEX_ARRAY);

            gl.glDisable(GL10.GL_CULL_FACE);
        }

        @Override
        public void onSurfaceChanged(
                GL10 gl, int w, int h) {

            width = w;
            height = Math.max(1, h);

            gl.glViewport(0, 0, width, height);
        }

        void color(GL10 gl,
                   int c, float shade) {

            gl.glColor4f(
                    Color.red(c) / 255f * shade,
                    Color.green(c) / 255f * shade,
                    Color.blue(c) / 255f * shade,
                    1);
        }

        void box(GL10 gl,
                 float x, float y, float z,
                 float w, float h, float d,
                 int c) {

            gl.glPushMatrix();

            gl.glTranslatef(x, y, z);

            gl.glScalef(w, h, d);

            cube.position(0);

            gl.glVertexPointer(
                    3, GL10.GL_FLOAT, 0, cube);

            for (int face = 0; face < 6; face++) {

                float shade =
                        face == 4 ? 1 :
                                face == 5 ? 0.5f :
                                        face % 2 == 0
                                                ? 0.82f : 0.68f;

                color(gl, c, shade);

                gl.glDrawArrays(
                        GL10.GL_TRIANGLE_STRIP,
                        face * 4, 4);
            }

            gl.glPopMatrix();
        }

        void projection(GL10 gl, float fov) {

            gl.glMatrixMode(GL10.GL_PROJECTION);

            gl.glLoadIdentity();

            GLU.gluPerspective(
                    gl,
                    fov,
                    width / (float) height,
                    0.06f,
                    150f);

            gl.glMatrixMode(GL10.GL_MODELVIEW);

            gl.glLoadIdentity();
        }

        @Override
        public void onDrawFrame(GL10 gl) {

            synchronized (lock) {

                update();

                gl.glClear(
                        GL10.GL_COLOR_BUFFER_BIT |
                                GL10.GL_DEPTH_BUFFER_BIT);

                float fov = aiming
                        ? currentSlot == 1 ? 27 : 48
                        : 70;

                projection(gl, fov);

                float rad =
                        (float) Math.toRadians(yaw);

                float eyeY = playerY + 1.65f;

                float lookY =
                        (float) Math.tan(
                                Math.toRadians(pitch));

                GLU.gluLookAt(
                        gl,
                        playerX,
                        eyeY,
                        playerZ,

                        playerX +
                                (float) Math.sin(rad),

                        eyeY + lookY,

                        playerZ +
                                (float) Math.cos(rad),

                        0, 1, 0);

                drawWorld(gl);

                for (Bot b : bots) {

                    if (!b.dead)
                        drawBot(gl, b);
                }

                drawEffects(gl);

                if (!playerDead) {

                    gl.glClear(
                            GL10.GL_DEPTH_BUFFER_BIT);

                    projection(gl, 65);

                    drawHeldWeapon(gl);
                }
            }

            hud.postInvalidateOnAnimation();
        }

        // =============================
        // 3D地图
        // =============================

        void drawWorld(GL10 gl) {

            box(gl, 40, -0.2f, 40,
                    80, 0.4f, 80,
                    0xFF68756A);

            // 中央道路

            box(gl, 40, 0.015f, 40,
                    14, 0.03f, 78,
                    0xFF555C62);

            box(gl, 40, 0.025f, 40,
                    78, 0.03f, 10,
                    0xFF555C62);

            // 道路标记

            for (int i = 4; i < 78; i += 6) {

                box(gl, 40, 0.05f, i,
                        0.15f, 0.02f, 2.4f,
                        0xFFDDD9B8);
            }

            // 地图边界

            box(gl, 40, 1.5f, 0,
                    80, 3, 0.5f,
                    0xFF888888);

            box(gl, 40, 1.5f, 80,
                    80, 3, 0.5f,
                    0xFF888888);

            box(gl, 0, 1.5f, 40,
                    0.5f, 3, 80,
                    0xFF888888);

            box(gl, 80, 1.5f, 40,
                    0.5f, 3, 80,
                    0xFF888888);

            // 建筑及掩体

            for (Wall w : walls) {

                float cx = w.x + w.w / 2;
                float cz = w.z + w.d / 2;

                box(gl, cx, w.h / 2, cz,
                        w.w, w.h, w.d,
                        w.color);

                box(gl, cx, w.h + 0.1f, cz,
                        w.w + 0.25f,
                        0.2f,
                        w.d + 0.25f,
                        0xFF404A52);

                if (w.h >= 5) {

                    for (float x = w.x + 1.5f;
                         x < w.x + w.w - 1;
                         x += 3) {

                        box(gl,
                                x, w.h - 1.5f,
                                w.z - 0.03f,
                                1.4f, 1.3f, 0.08f,
                                0xFF304D63);

                        box(gl,
                                x, w.h - 1.5f,
                                w.z + w.d + 0.03f,
                                1.4f, 1.3f, 0.08f,
                                0xFF304D63);
                    }
                }
            }

            // 蓝红双方出生区

            box(gl, 40, 0.04f, 72,
                    12, 0.04f, 6,
                    0xFF386E9B);

            box(gl, 40, 0.04f, 8,
                    12, 0.04f, 6,
                    0xFF9B4848);
        }

        // =============================
        // 3D人物
        // =============================

        void drawBot(GL10 gl, Bot b) {

            gl.glPushMatrix();

            gl.glTranslatef(b.x, 0, b.z);

            gl.glRotatef(
                    b.angle, 0, 1, 0);

            int uniform = b.enemy
                    ? 0xFFAA4545
                    : 0xFF326BA6;

            float step =
                    (float) Math.sin(
                            b.phase * 5) * 0.08f;

            // 腿部

            box(gl, -0.19f, 0.42f, step,
                    0.27f, 0.84f, 0.3f,
                    0xFF30373D);

            box(gl, 0.19f, 0.42f, -step,
                    0.27f, 0.84f, 0.3f,
                    0xFF30373D);

            // 靴子

            box(gl, -0.19f, 0.1f, 0.08f,
                    0.3f, 0.2f, 0.45f,
                    0xFF161C22);

            box(gl, 0.19f, 0.1f, 0.08f,
                    0.3f, 0.2f, 0.45f,
                    0xFF161C22);

            // 身体

            box(gl, 0, 1.15f, 0,
                    0.7f, 0.72f, 0.4f,
                    uniform);

            // 防具

            box(gl, 0, 1.17f, 0.24f,
                    0.52f, 0.53f, 0.12f,
                    0xFF4B5357);

            // 手臂

            box(gl, -0.46f, 1.17f, 0.13f,
                    0.23f, 0.5f, 0.25f,
                    uniform);

            box(gl, 0.46f, 1.17f, 0.13f,
                    0.23f, 0.5f, 0.25f,
                    uniform);

            // 头部

            box(gl, 0, 1.72f, 0,
                    0.4f, 0.42f, 0.38f,
                    0xFFC9A58A);

            // 头盔

            box(gl, 0, 1.91f, 0,
                    0.46f, 0.22f, 0.45f,
                    0xFF323D46);

            // 护目镜

            box(gl, 0, 1.77f, 0.21f,
                    0.38f, 0.11f, 0.06f,
                    0xFF17232C);

            // AI手持虚拟武器

            box(gl, 0.28f, 1.23f, 0.48f,
                    0.16f, 0.18f, 0.72f,
                    0xFF252C34);

            box(gl, 0.28f, 1.23f, 0.93f,
                    0.08f, 0.08f, 0.28f,
                    0xFF11171D);

            // 头顶血条

            box(gl, 0, 2.22f, 0,
                    0.85f, 0.08f, 0.08f,
                    0xFF333333);

            box(gl,
                    -0.425f +
                            0.425f * b.hp / 100f,
                    2.22f, 0,
                    0.85f * b.hp / 100f,
                    0.09f, 0.09f,
                    0xFF49E67B);

            gl.glPopMatrix();
        }

        // =============================
        // 射击特效
        // =============================

        void drawEffects(GL10 gl) {

            gl.glLineWidth(3);

            for (Effect e : effects) {

                lineBuffer.clear();

                lineBuffer.put(e.x);
                lineBuffer.put(e.y);
                lineBuffer.put(e.z);

                lineBuffer.put(e.tx);
                lineBuffer.put(e.ty);
                lineBuffer.put(e.tz);

                lineBuffer.position(0);

                gl.glVertexPointer(
                        3, GL10.GL_FLOAT,
                        0, lineBuffer);

                color(gl,
                        e.enemy
                                ? 0xFFFF7777
                                : 0xFFFFDF78,
                        1);

                gl.glDrawArrays(
                        GL10.GL_LINES, 0, 2);
            }
        }

        // =============================
        // 第一人称手持武器
        // =============================

        void drawHeldWeapon(GL10 gl) {

            MainActivity.Weapon w =
                    weapons[currentSlot];

            gl.glPushMatrix();

            float bob =
                    (Math.abs(moveX) +
                            Math.abs(moveY)) > 0.1f
                            ? (float) Math.sin(walkTime)
                            * 0.025f : 0;

            float offsetX = aiming ? 0 : 0.32f;

            float offsetY = aiming ? -0.23f : -0.38f;

            gl.glTranslatef(
                    offsetX,
                    offsetY + bob,
                    -0.65f + recoil);

            if (reloadUntil[currentSlot] != 0) {

                gl.glRotatef(
                        25, 1, 0, 0);
            }

            int accent =
                    MainActivity.COLORS[w.grade];

            int metal = host.metalColor(w.style);

            // 手臂

            box(gl, 0.15f, -0.15f, 0.1f,
                    0.19f, 0.2f, 0.5f,
                    0xFF67715C);

            box(gl, -0.18f, -0.12f, -0.3f,
                    0.17f, 0.18f, 0.42f,
                    0xFF67715C);

            if (w.type == MainActivity.KNIFE) {

                box(gl, 0, 0, 0,
                        0.11f, 0.12f, 0.25f,
                        0xFF282C32);

                box(gl, 0, 0, -0.38f,
                        0.06f, 0.13f, 0.55f,
                        0xFFD4DCE4);

                box(gl, 0, 0, -0.13f,
                        0.19f, 0.05f, 0.08f,
                        accent);

            } else {

                boolean sniper =
                        w.type == MainActivity.SNIPER;

                boolean pistol =
                        w.type == MainActivity.PISTOL;

                float length = pistol
                        ? 0.4f
                        : sniper ? 0.95f : 0.72f;

                box(gl, 0, 0, -0.18f,
                        0.18f, 0.18f, length,
                        metal);

                box(gl, 0, 0.1f, -0.18f,
                        0.15f, 0.035f, length,
                        accent);

                box(gl, 0, -0.18f, -0.03f,
                        0.12f, 0.3f, 0.15f,
                        0xFF23282E);

                box(gl, 0, 0, -0.65f,
                        0.075f, 0.075f,
                        sniper ? 0.65f : 0.35f,
                        0xFF20252B);

                if (sniper) {

                    box(gl, 0, 0.19f, -0.18f,
                            0.18f, 0.17f, 0.4f,
                            0xFF252D35);

                    box(gl, 0, 0.19f, 0.04f,
                            0.12f, 0.12f, 0.02f,
                            0xFF5CC6EC);

                } else {

                    box(gl, 0, 0.16f, -0.38f,
                            0.045f, 0.08f, 0.04f,
                            accent);
                }

                if (muzzleFlash > 0) {

                    box(gl, 0, 0, -1.0f,
                            0.2f, 0.2f, 0.25f,
                            0xFFFFC54D);
                }
            }

            gl.glPopMatrix();
        }
    }

    // =============================
    // HUD及触摸操作
    // =============================

    class HUD extends View {

        final Paint p =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        float w, h;

        float unit = 1;

        int joyId = -1;
        int aimId = -1;
        int fireId = -1;

        float lastAimX;
        float lastAimY;

        HUD() {

            super(host);

            setFocusable(true);
        }

        void text(Canvas c, String s,
                  float x, float y,
                  float size, int color) {

            p.setStyle(Paint.Style.FILL);

            p.setColor(color);

            p.setTextSize(size);

            p.setTypeface(
                    Typeface.DEFAULT_BOLD);

            c.drawText(s, x, y, p);
        }

        void panel(Canvas c,
                   float x, float y,
                   float width, float height,
                   int color) {

            p.setStyle(Paint.Style.FILL);

            p.setColor(color);

            c.drawRoundRect(
                    x, y,
                    x + width, y + height,
                    9, 9, p);
        }

        void button(Canvas c,
                    float x, float y,
                    float r, String name,
                    int color) {

            p.setStyle(Paint.Style.FILL);

            p.setColor(color);

            c.drawCircle(x, y, r, p);

            p.setColor(Color.WHITE);

            p.setTextSize(14);

            c.drawText(
                    name,
                    x - p.measureText(name) / 2,
                    y + 5, p);
        }

        @Override
        protected void onDraw(Canvas c) {

            super.onDraw(c);

            unit = Math.max(
                    0.5f, getHeight() / 400f);

            w = getWidth() / unit;
            h = getHeight() / unit;

            c.save();

            c.scale(unit, unit);

            synchronized (lock) {

                drawStatus(c);

                drawMinimap(c);

                drawControls(c);

                drawCrosshair(c);

                if (damageFlash > 0) {

                    p.setColor(Color.argb(
                            (int) (damageFlash * 130),
                            255, 0, 0));

                    c.drawRect(0, 0, w, h, p);
                }

                if (playerDead) {

                    panel(c,
                            w / 2 - 110,
                            h / 2 - 40,
                            220, 80,
                            0xCC101827);

                    String message =
                            elimination()
                                    ? "等待本回合结束"
                                    : "等待复活";

                    text(c, message,
                            w / 2 - 65,
                            h / 2 + 5,
                            20, Color.WHITE);
                }
            }

            c.restore();
        }

        void drawStatus(Canvas c) {

            panel(c, 8, 8,
                    140, 66, 0xBB101827);

            text(c, "HP " + playerHP,
                    16, 29, 19,
                    0xFF56F58C);

            text(c, "护甲 " + playerArmor,
                    16, 49, 14,
                    0xFF58CFFF);

            panel(c, 16, 57,
                    120, 6, 0xFF333333);

            panel(c, 16, 57,
                    120 * playerHP / 100f,
                    6, 0xFF56F58C);

            panel(c, w / 2 - 110, 6,
                    220, 49, 0xCC101827);

            text(c, "BLUE " + blueScore,
                    w / 2 - 98, 25,
                    17, 0xFF59C9FF);

            text(c, "RED " + redScore,
                    w / 2 + 35, 25,
                    17, 0xFFFF6464);

            long seconds =
                    (SystemClock.uptimeMillis()
                            - startTime) / 1000;

            String timer = String.format(
                    Locale.US,
                    "%02d:%02d",
                    seconds / 60,
                    seconds % 60);

            if (elimination()) {

                timer = "回合 " + round +
                        "  " + blueRounds +
                        ":" + redRounds;
            }

            text(c, timer,
                    w / 2 - 35, 44,
                    13, Color.WHITE);

            text(c,
                    "击杀 " + kills +
                            "  死亡 " + deaths,
                    12, 91,
                    13, Color.WHITE);

            panel(c,
                    w / 2 - 105,
                    h - 52,
                    210, 45,
                    0xCC101827);

            String ammunition;

            if (currentSlot == 3) {

                ammunition = "∞";

            } else if (
                    reloadUntil[currentSlot] != 0) {

                ammunition = "换弹中";

            } else {

                ammunition =
                        ammo[currentSlot] + "/" +
                                reserve[currentSlot];
            }

            text(c, ammunition,
                    w / 2 - 32,
                    h - 33,
                    18, Color.WHITE);

            text(c,
                    weapons[currentSlot].name,
                    w / 2 - 75,
                    h - 15,
                    13,
                    MainActivity.COLORS[
                            weapons[currentSlot].grade]);
        }

        void drawMinimap(Canvas c) {

            float size = 100;

            float x = w - size - 12;
            float y = 48;

            float scale = size / MAP_SIZE;

            panel(c, x, y,
                    size, size,
                    0xBB101827);

            p.setColor(0xFF71818D);

            for (Wall wall : walls) {

                c.drawRect(
                        x + wall.x * scale,
                        y + wall.z * scale,
                        x + (wall.x + wall.w) * scale,
                        y + (wall.z + wall.d) * scale,
                        p);
            }

            for (Bot b : bots) {

                if (b.dead) continue;

                p.setColor(b.enemy
                        ? 0xFFFF5555
                        : 0xFF4CBFFF);

                c.drawCircle(
                        x + b.x * scale,
                        y + b.z * scale,
                        2.5f, p);
            }

            p.setColor(0xFF52FF91);

            c.drawCircle(
                    x + playerX * scale,
                    y + playerZ * scale,
                    3.5f, p);
        }

        void drawControls(Canvas c) {

            float jx = 65;
            float jy = h - 70;

            p.setColor(0x557DA7C8);

            c.drawCircle(jx, jy, 51, p);

            p.setColor(0xAAC9E7FF);

            c.drawCircle(
                    jx + moveX * 33,
                    jy - moveY * 33,
                    19, p);

            button(c, w - 48, h - 47,
                    35, "射击",
                    0xCCBC3F3F);

            button(c, w - 48, h - 120,
                    27, "换弹",
                    0xBB355779);

            button(c, w - 115, h - 48,
                    27, "开镜",
                    aiming
                            ? 0xCC278EAD
                            : 0xBB355779);

            button(c, w - 115, h - 112,
                    27, "跳跃",
                    0xBB355779);

            button(c, 145, h - 40,
                    26, "冲刺",
                    sprinting
                            ? 0xCC229D68
                            : 0xBB355779);

            String[] names = {
                    "步枪", "狙击", "手枪", "刀"
            };

            for (int i = 0; i < 4; i++) {

                float x = w - 180 + i * 43;

                panel(c, x, 7, 39, 29,
                        i == currentSlot
                                ? 0xDD168DCC
                                : 0xBB30465D);

                text(c, names[i],
                        x + 6, 26,
                        12, Color.WHITE);
            }

            button(c, 174, 25,
                    17, "退",
                    0xBB40566D);
        }

        void drawCrosshair(Canvas c) {

            float cx = w / 2;
            float cy = h / 2;

            if (aiming && currentSlot == 1) {

                float r = h * 0.43f;

                Path mask = new Path();

                mask.addRect(
                        0, 0, w, h,
                        Path.Direction.CW);

                mask.addCircle(
                        cx, cy, r,
                        Path.Direction.CCW);

                mask.setFillType(
                        Path.FillType.EVEN_ODD);

                p.setColor(0xDD000000);

                c.drawPath(mask, p);

                p.setStyle(Paint.Style.STROKE);

                p.setStrokeWidth(3);

                p.setColor(Color.BLACK);

                c.drawCircle(cx, cy, r, p);

                c.drawLine(
                        cx - r, cy,
                        cx + r, cy, p);

                c.drawLine(
                        cx, cy - r,
                        cx, cy + r, p);

                p.setStyle(Paint.Style.FILL);

            } else {

                p.setColor(Color.WHITE);

                p.setStrokeWidth(1.8f);

                c.drawLine(
                        cx - 12, cy,
                        cx - 4, cy, p);

                c.drawLine(
                        cx + 4, cy,
                        cx + 12, cy, p);

                c.drawLine(
                        cx, cy - 12,
                        cx, cy - 4, p);

                c.drawLine(
                        cx, cy + 4,
                        cx, cy + 12, p);

                c.drawCircle(cx, cy, 1.5f, p);
            }
        }

        boolean near(float x, float y,
                     float cx, float cy,
                     float radius) {

            return distance(x, y, cx, cy)
                    <= radius;
        }

        void joystick(float x, float y) {

            float dx = x - 65;
            float dy = y - (h - 70);

            float length =
                    (float) Math.hypot(dx, dy);

            if (length > 40) {

                dx *= 40 / length;
                dy *= 40 / length;
            }

            moveX = dx / 40;
            moveY = -dy / 40;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {

            synchronized (lock) {

                int action = e.getActionMasked();

                int index = e.getActionIndex();

                if (action ==
                        MotionEvent.ACTION_CANCEL) {

                    joyId = -1;
                    aimId = -1;
                    fireId = -1;

                    moveX = 0;
                    moveY = 0;

                    firing = false;

                    return true;
                }

                int id = e.getPointerId(index);

                float x = e.getX(index) / unit;
                float y = e.getY(index) / unit;

                if (action == MotionEvent.ACTION_DOWN
                        || action ==
                        MotionEvent.ACTION_POINTER_DOWN) {

                    if (near(x, y, 174, 25, 22)) {

                        pauseMenu();

                        return true;
                    }

                    if (!active || playerDead)
                        return true;

                    if (y < 40 && x > w - 185) {

                        int slot =
                                (int) ((x - w + 180)
                                        / 43);

                        switchWeapon(slot);

                    } else if (near(
                            x, y,
                            w - 48, h - 47, 42)) {

                        fireId = id;

                        firing = true;

                        shoot(SystemClock.uptimeMillis());

                    } else if (near(
                            x, y,
                            w - 48, h - 120, 30)) {

                        reload();

                    } else if (near(
                            x, y,
                            w - 115, h - 48, 30)) {

                        aiming = !aiming;

                    } else if (near(
                            x, y,
                            w - 115, h - 112, 30)) {

                        jump();

                    } else if (near(
                            x, y,
                            145, h - 40, 30)) {

                        sprinting = !sprinting;

                    } else if (
                            x < w * 0.3f &&
                                    y > h * 0.55f &&
                                    joyId == -1) {

                        joyId = id;

                        joystick(x, y);

                    } else if (aimId == -1) {

                        aimId = id;

                        lastAimX = x;
                        lastAimY = y;
                    }

                    return true;
                }

                if (action ==
                        MotionEvent.ACTION_MOVE) {

                    for (int i = 0;
                         i < e.getPointerCount();
                         i++) {

                        int pointer =
                                e.getPointerId(i);

                        float px = e.getX(i) / unit;
                        float py = e.getY(i) / unit;

                        if (pointer == joyId) {

                            joystick(px, py);
                        }

                        if (pointer == aimId) {

                            float sensitivity =
                                    aiming ? 0.15f : 0.32f;

                            yaw -=
                                    (px - lastAimX)
                                            * sensitivity;

                            pitch = clamp(
                                    pitch -
                                            (py - lastAimY)
                                                    * sensitivity,
                                    -70, 70);

                            lastAimX = px;
                            lastAimY = py;
                        }
                    }

                    return true;
                }

                if (action == MotionEvent.ACTION_UP
                        || action ==
                        MotionEvent.ACTION_POINTER_UP) {

                    if (id == joyId) {

                        joyId = -1;

                        moveX = 0;
                        moveY = 0;
                    }

                    if (id == aimId) {

                        aimId = -1;
                    }

                    if (id == fireId) {

                        fireId = -1;

                        firing = false;
                    }

                    return true;
                }

                return true;
            }
        }
    }

    // =============================
    // 暂停菜单
    // =============================

    void pauseMenu() {

        active = false;

        firing = false;

        moveX = 0;
        moveY = 0;

        new AlertDialog.Builder(host)

                .setTitle("游戏暂停")

                .setItems(
                        new String[]{
                                "继续游戏",
                                "重新开始",
                                "返回大厅"
                        },

                        (d, which) -> {

                            synchronized (lock) {

                                if (which == 0) {

                                    active = true;

                                    lastTime =
                                            SystemClock.uptimeMillis();

                                } else if (which == 1) {

                                    resetMatch();

                                } else {

                                    host.saveGame();

                                    host.showMenu();
                                }
                            }
                        })

                .setOnCancelListener(d -> {

                    synchronized (lock) {

                        active = true;

                        lastTime =
                                SystemClock.uptimeMillis();
                    }
                })

                .show();
    }

    void updateHUD() {

        if (hud != null) {

            hud.postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDetachedFromWindow() {

        active = false;
        firing = false;

        if (surface != null) {

            surface.onPause();
        }

        super.onDetachedFromWindow();
    }
}
