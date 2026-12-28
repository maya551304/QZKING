package com.qzking.game;

import android.app.AlertDialog;
import android.graphics.*;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.SystemClock;
import android.view.*;
import android.widget.FrameLayout;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * QZKING V4.1
 * 完整战斗视图：保留原有玩法、AI、HUD 和触控逻辑，
 * 实战场景统一使用 OpenGL ES 2.0 渲染。
 */
public class GameView extends FrameLayout {

    static final String VERSION = "V4.1";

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

    float playerX = 40f, playerZ = 65f, playerY = 0f;
    float yaw = 180f, pitch = 0f;
    float moveX = 0f, moveY = 0f;
    float verticalSpeed = 0f;

    boolean grounded = true;
    boolean firing = false;
    boolean sprinting = false;
    boolean aiming = false;

    int playerHP = 100;
    int playerArmor = 0;
    int kills = 0, deaths = 0;
    int blueScore = 0, redScore = 0;
    int blueRounds = 0, redRounds = 0;
    int round = 1;
    int currentSlot = 0;

    boolean gameFinished = false;
    boolean playerDead = false;

    long respawnAt = 0L;
    long lastTime = 0L;
    long startTime = 0L;

    float recoil = 0f;
    float muzzleFlash = 0f;
    float damageFlash = 0f;
    float walkTime = 0f;

    final MainActivity.Weapon[] weapons = new MainActivity.Weapon[4];
    final int[] ammo = new int[4];
    final int[] reserve = new int[4];
    final long[] reloadUntil = new long[4];
    final long[] lastShot = new long[4];

    class Wall {
        float x, z, w, d, h;
        int color;

        Wall(float x, float z, float w, float d, float h, int color) {
            this.x = x; this.z = z; this.w = w;
            this.d = d; this.h = h; this.color = color;
        }
    }

    class Bot {
        float x, z, angle;
        float hp = 100f;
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

    class Effect {
        float x, y, z, tx, ty, tz;
        float life = 0.10f;
        boolean enemy;

        Effect(float x, float y, float z,
               float tx, float ty, float tz, boolean enemy) {
            this.x = x; this.y = y; this.z = z;
            this.tx = tx; this.ty = ty; this.tz = tz;
            this.enemy = enemy;
        }
    }

    public GameView(MainActivity activity, int gameMode) {
        super(activity);
        host = activity;
        mode = gameMode;

        setBackgroundColor(Color.BLACK);
        initMap();
        resetMatch();

        surface = new GLSurfaceView(activity);
        surface.setEGLContextClientVersion(2);
        surface.setPreserveEGLContextOnPause(true);
        surface.setRenderer(new WorldRenderer());
        surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        addView(surface, new LayoutParams(-1, -1));

        hud = new HUD();
        addView(hud, new LayoutParams(-1, -1));
        setFocusable(true);
    }

    boolean training() {
        return mode == MainActivity.MODE_TRAINING;
    }

    boolean elimination() {
        return mode == MainActivity.MODE_ELIMINATION;
    }

    boolean teamMode() {
        return mode != MainActivity.MODE_SOLO && !training();
    }

    int forcedSlot() {
        if (mode == MainActivity.MODE_SNIPER) return 1;
        if (mode == MainActivity.MODE_PISTOL) return 2;
        if (mode == MainActivity.MODE_KNIFE) return 3;
        return -1;
    }

    void initMap() {
        walls.clear();
        walls.add(new Wall(15, 15, 12, 10, 7, 0xFF77838C));
        walls.add(new Wall(55, 15, 12, 10, 7, 0xFF9A8A76));
        walls.add(new Wall(15, 45, 11, 10, 5, 0xFF75898B));
        walls.add(new Wall(55, 45, 11, 10, 5, 0xFF898D96));
        walls.add(new Wall(35, 33, 10, 8, 4, 0xFF556A7A));
        walls.add(new Wall(7, 31, 5, 12, 3, 0xFF956446));
        walls.add(new Wall(68, 31, 5, 12, 3, 0xFF426F91));
        walls.add(new Wall(25, 58, 7, 3, 2, 0xFF777777));
        walls.add(new Wall(48, 58, 7, 3, 2, 0xFF777777));
        walls.add(new Wall(27, 8, 7, 3, 2, 0xFF777777));
        walls.add(new Wall(46, 8, 7, 3, 2, 0xFF777777));
    }

    void resetMatch() {
        kills = deaths = 0;
        blueScore = redScore = 0;
        blueRounds = redRounds = 0;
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
            for (int i = 0; i < 4; i++) bots.add(new Bot(false, i));
        }

        int count = training() ? 8 : 5;
        for (int i = 0; i < count; i++) bots.add(new Bot(true, i % 5));
    }

    void resetPlayer() {
        playerX = 40f;
        playerZ = 70f;
        playerY = 0f;
        yaw = 180f;
        pitch = 0f;
        playerHP = 100;
        playerArmor = host.currentArmor().durability;
        grounded = true;
        verticalSpeed = 0f;
        playerDead = false;
        firing = sprinting = aiming = false;
        moveX = moveY = 0f;

        for (int i = 0; i < 4; i++) {
            weapons[i] = host.getSlotWeapon(i);
            ammo[i] = weapons[i].magazine;
            reserve[i] = weapons[i].magazine * 4;
            reloadUntil[i] = 0L;
            lastShot[i] = 0L;
        }

        currentSlot = forcedSlot() >= 0 ? forcedSlot() : 0;
    }

    void resetBot(Bot b) {
        boolean placed = false;
        for (int i = 0; i < 100; i++) {
            float x = 8f + random.nextFloat() * 64f;
            float z = b.enemy
                    ? 5f + random.nextFloat() * 8f
                    : 64f + random.nextFloat() * 10f;
            if (!blocked(x, z, 0.7f)) {
                b.x = x;
                b.z = z;
                placed = true;
                break;
            }
        }
        if (!placed) {
            b.x = b.enemy ? 40f : 38f;
            b.z = b.enemy ? 8f : 68f;
        }
        b.hp = 100f;
        b.dead = false;
        b.attackTimer = 1f + random.nextFloat();
        b.angle = b.enemy ? 0f : 180f;
    }

    boolean blocked(float x, float z, float radius) {
        if (x < radius + 1f || z < radius + 1f ||
                x > MAP_SIZE - radius - 1f ||
                z > MAP_SIZE - radius - 1f) return true;

        for (Wall w : walls) {
            if (x > w.x - radius && x < w.x + w.w + radius &&
                    z > w.z - radius && z < w.z + w.d + radius) {
                return true;
            }
        }
        return false;
    }

    boolean visible(float x1, float z1, float x2, float z2) {
        float dx = x2 - x1, dz = z2 - z1;
        float len = (float) Math.hypot(dx, dz);
        int steps = Math.max(1, (int) (len / 0.3f));
        for (int i = 1; i < steps; i++) {
            float t = i / (float) steps;
            if (blocked(x1 + dx * t, z1 + dz * t, 0.05f)) return false;
        }
        return true;
    }

    float distance(float x1, float z1, float x2, float z2) {
        return (float) Math.hypot(x1 - x2, z1 - z2);
    }

    float clamp(float v, float a, float b) {
        return Math.max(a, Math.min(b, v));
    }

    void updatePlayer(float dt) {
        if (playerDead) {
            if (!elimination() &&
                    SystemClock.uptimeMillis() >= respawnAt) resetPlayer();
            return;
        }

        float speed = sprinting ? 7.5f : 4.8f;
        if (aiming) speed *= 0.55f;

        float rad = (float) Math.toRadians(yaw);
        float fx = (float) Math.sin(rad);
        float fz = (float) Math.cos(rad);
        float rx = -fz, rz = fx;

        float dx = (fx * moveY + rx * moveX) * speed * dt;
        float dz = (fz * moveY + rz * moveX) * speed * dt;

        if (!blocked(playerX + dx, playerZ, 0.55f)) playerX += dx;
        if (!blocked(playerX, playerZ + dz, 0.55f)) playerZ += dz;

        if (Math.abs(moveX) + Math.abs(moveY) > 0.1f) {
            walkTime += dt * (sprinting ? 14f : 9f);
        }

        if (!grounded) {
            verticalSpeed -= 12f * dt;
            playerY += verticalSpeed * dt;
            if (playerY <= 0f) {
                playerY = 0f;
                grounded = true;
                verticalSpeed = 0f;
            }
        }
    }

    void jump() {
        if (grounded && !playerDead) {
            grounded = false;
            verticalSpeed = 5.2f;
        }
    }

    void switchWeapon(int slot) {
        if (slot < 0 || slot > 3) return;
        if (forcedSlot() >= 0 && forcedSlot() != slot) return;
        currentSlot = slot;
        aiming = false;
        recoil = 0f;
    }

    void reload() {
        int s = currentSlot;
        MainActivity.Weapon w = weapons[s];
        if (w.type == MainActivity.KNIFE) return;
        if (reloadUntil[s] != 0L || ammo[s] >= w.magazine || reserve[s] <= 0) return;
        reloadUntil[s] = SystemClock.uptimeMillis() + w.reloadTime;
    }

    void updateReload(long now) {
        for (int i = 0; i < 4; i++) {
            if (reloadUntil[i] != 0L && now >= reloadUntil[i]) {
                int needed = weapons[i].magazine - ammo[i];
                int amount = Math.min(needed, reserve[i]);
                ammo[i] += amount;
                reserve[i] -= amount;
                reloadUntil[i] = 0L;
            }
        }
    }

    void shoot(long now) {
        if (playerDead || gameFinished) return;

        int s = currentSlot;
        MainActivity.Weapon w = weapons[s];
        if (reloadUntil[s] != 0L || now - lastShot[s] < w.interval) return;

        boolean knife = w.type == MainActivity.KNIFE;
        if (!knife && ammo[s] <= 0) {
            reload();
            return;
        }

        lastShot[s] = now;
        if (!knife) ammo[s]--;

        recoil = knife ? 0.1f : 0.15f;
        muzzleFlash = knife ? 0f : 0.08f;

        float rad = (float) Math.toRadians(yaw);
        float dx = (float) Math.sin(rad);
        float dz = (float) Math.cos(rad);
        float range = knife ? 2.4f : Math.min(75f, w.range / 12f);
        float eyeY = playerY + 1.65f;
        float vertical = (float) Math.tan(Math.toRadians(pitch));

        Bot target = null;
        float best = range;

        for (Bot b : bots) {
            if (!b.enemy || b.dead) continue;

            float bx = b.x - playerX;
            float bz = b.z - playerZ;
            float along = bx * dx + bz * dz;
            if (along <= 0f || along > best) continue;

            float side = Math.abs(bx * dz - bz * dx);
            float hitY = eyeY + vertical * along;

            if (side < (knife ? 1.1f : 0.65f) &&
                    (knife || (hitY > 0f && hitY < 2.2f)) &&
                    visible(playerX, playerZ, b.x, b.z)) {
                best = along;
                target = b;
            }
        }

        float endX = playerX, endZ = playerZ, endY = eyeY;
        for (float d = 0.3f; d <= best; d += 0.3f) {
            float x = playerX + dx * d;
            float z = playerZ + dz * d;
            if (blocked(x, z, 0.05f)) break;
            endX = x;
            endZ = z;
            endY = eyeY + vertical * d;
        }

        if (!knife) {
            effects.add(new Effect(playerX + dx, eyeY - 0.2f, playerZ + dz,
                    endX, endY, endZ, false));
        }

        if (target != null) {
            target.hp -= w.damage;
            if (target.hp <= 0f) killBot(target, true);
        }

        if (!knife && ammo[s] == 0) reload();
    }

    void updateBots(float dt, long now) {
        for (Bot b : bots) {
            if (b.dead) {
                if (!elimination() && now >= b.respawnAt) resetBot(b);
                continue;
            }

            Bot target = null;
            boolean targetPlayer = false;
            float tx = 0f, tz = 0f;
            float nearest = 9999f;

            if (b.enemy && !playerDead) {
                nearest = distance(b.x, b.z, playerX, playerZ);
                tx = playerX;
                tz = playerZ;
                targetPlayer = true;
            }

            for (Bot other : bots) {
                if (other == b || other.dead || other.enemy == b.enemy) continue;
                float d = distance(b.x, b.z, other.x, other.z);
                if (d < nearest) {
                    nearest = d;
                    target = other;
                    targetPlayer = false;
                    tx = other.x;
                    tz = other.z;
                }
            }

            if (nearest >= 9999f) continue;

            float dx = tx - b.x, dz = tz - b.z;
            float d = Math.max(0.01f, nearest);
            dx /= d;
            dz /= d;
            b.angle = (float) Math.toDegrees(Math.atan2(dx, dz));

            boolean canSee = visible(b.x, b.z, tx, tz);
            boolean melee = mode == MainActivity.MODE_KNIFE || b.role == 4;
            float desired = melee ? 1.5f : (b.role == 1 ? 20f : 10f);
            float mx = 0f, mz = 0f;

            if (nearest > desired || !canSee) {
                mx = dx;
                mz = dz;
            } else if (!melee) {
                b.phase += dt;
                mx = dz * (float) Math.sin(b.phase) * 0.45f;
                mz = -dx * (float) Math.sin(b.phase) * 0.45f;
            }

            for (Bot other : bots) {
                if (other == b || other.dead) continue;
                float gap = distance(b.x, b.z, other.x, other.z);
                if (gap < 1.5f && gap > 0.01f) {
                    mx += (b.x - other.x) / gap * 0.8f;
                    mz += (b.z - other.z) / gap * 0.8f;
                }
            }

            float speed = b.speed * (b.role == 4 ? 1.3f : 1f);
            float nx = b.x + mx * speed * dt;
            float nz = b.z + mz * speed * dt;

            if (!blocked(nx, b.z, 0.6f)) b.x = nx;
            if (!blocked(b.x, nz, 0.6f)) b.z = nz;

            if (blocked(nx, nz, 0.6f)) {
                float sx = b.x + dz * speed * dt;
                float sz = b.z - dx * speed * dt;
                if (!blocked(sx, sz, 0.6f)) {
                    b.x = sx;
                    b.z = sz;
                }
            }

            b.attackTimer -= dt;
            float attackRange = melee ? 2.2f : (b.role == 1 ? 45f : 28f);

            if (b.attackTimer <= 0f && nearest < attackRange && canSee) {
                b.attackTimer = 0.9f + random.nextFloat();
                float accuracy = 0.48f + host.selectedTier * 0.12f;

                if (!melee) {
                    effects.add(new Effect(b.x, 1.4f, b.z, tx, 1.3f, tz, b.enemy));
                }

                if (random.nextFloat() < accuracy || melee) {
                    float damage = melee ? 18f : 7f + host.selectedTier * 3f;
                    if (targetPlayer) {
                        damagePlayer(damage);
                    } else if (target != null && !target.dead) {
                        target.hp -= damage;
                        if (target.hp <= 0f) killBot(target, false);
                    }
                }
            }
        }
    }

    void killBot(Bot b, boolean byPlayer) {
        if (b.dead) return;
        b.dead = true;
        b.respawnAt = SystemClock.uptimeMillis() + 2500L;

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
        if (playerDead || gameFinished) return;

        float reduction = playerArmor > 0 ? host.currentArmor().reduction : 0f;
        float actual = damage * (1f - reduction);
        int absorb = Math.min(playerArmor, (int) (actual * 0.6f));
        playerArmor -= absorb;
        actual -= absorb;

        playerHP = Math.max(0, playerHP - (int) Math.ceil(actual));
        damageFlash = 0.3f;

        if (playerHP <= 0) {
            deaths++;
            redScore++;
            playerDead = true;
            firing = false;
            respawnAt = SystemClock.uptimeMillis() + 3000L;
            if (mode == MainActivity.MODE_SOLO) finishGame(false);
        }
    }

    void checkMatch() {
        if (training() || gameFinished) return;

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

                if (blueRounds >= 3) finishGame(true);
                else if (redRounds >= 3) finishGame(false);
                else {
                    round++;
                    resetRound();
                }
            }
        } else {
            if (blueScore >= 30) finishGame(true);
            else if (redScore >= 30) finishGame(false);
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
                host.points = Math.max(0, host.points - 20);
            }
            host.saveGame();

            new AlertDialog.Builder(host)
                    .setTitle(victory ? "战斗胜利" : "战斗失败")
                    .setMessage("击杀：" + kills +
                            "\n死亡：" + deaths +
                            "\n蓝队：" + blueScore +
                            "\n红队：" + redScore +
                            "\n段位：" + host.rankName() +
                            "\n积分：" + host.points)
                    .setPositiveButton("返回大厅", (d, w) -> host.showMenu())
                    .setNegativeButton("重新开始", (d, w) -> {
                        synchronized (lock) { resetMatch(); }
                    })
                    .setOnCancelListener(d -> host.showMenu())
                    .show();
        });
    }

    void update() {
        long now = SystemClock.uptimeMillis();
        float dt = clamp((now - lastTime) / 1000f, 0f, 0.05f);
        lastTime = now;
        if (!active || gameFinished) return;

        updatePlayer(dt);
        updateReload(now);
        updateBots(dt, now);
        if (firing) shoot(now);

        recoil = Math.max(0f, recoil - dt * 1.6f);
        muzzleFlash = Math.max(0f, muzzleFlash - dt);
        damageFlash = Math.max(0f, damageFlash - dt);

        for (int i = effects.size() - 1; i >= 0; i--) {
            Effect e = effects.get(i);
            e.life -= dt;
            if (e.life <= 0f) effects.remove(i);
        }
        checkMatch();
    }

    // =========================================================
    // OpenGL ES 2.0 renderer
    // =========================================================

    class WorldRenderer implements GLSurfaceView.Renderer {

        int width = 1, height = 1;
        int program, aPosition, aNormal, uMvp, uModel, uColor;
        FloatBuffer cubeBuffer, cylinderBuffer, lineBuffer;
        int cubeVertexCount = 36;
        int cylinderVertexCount = 0;

        final float[] projection = new float[16];
        final float[] view = new float[16];
        final float[] vp = new float[16];
        final float[] identity = new float[16];
        final float[] local = new float[16];
        final float[] model = new float[16];
        final float[] mvp = new float[16];
        final float[] parent = new float[16];

        final String vertexShader =
                "attribute vec3 aPosition;\n" +
                "attribute vec3 aNormal;\n" +
                "uniform mat4 uMvp;\n" +
                "uniform mat4 uModel;\n" +
                "varying vec3 vNormal;\n" +
                "void main(){\n" +
                " gl_Position=uMvp*vec4(aPosition,1.0);\n" +
                " vNormal=normalize((uModel*vec4(aNormal,0.0)).xyz);\n" +
                "}\n";

        final String fragmentShader =
                "precision mediump float;\n" +
                "uniform vec4 uColor;\n" +
                "varying vec3 vNormal;\n" +
                "void main(){\n" +
                " vec3 n=normalize(vNormal);\n" +
                " vec3 lightDir=normalize(vec3(-0.45,0.85,0.55));\n" +
                " float diffuse=max(dot(n,lightDir),0.0);\n" +
                " float light=0.38+0.62*diffuse;\n" +
                " gl_FragColor=vec4(uColor.rgb*light,uColor.a);\n" +
                "}\n";

        WorldRenderer() {
            cubeBuffer = createCube();
            cubeVertexCount = 36;
            cylinderBuffer = createCylinder(24);
            cylinderVertexCount = 24 * 12;
            lineBuffer = ByteBuffer.allocateDirect(12 * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            Matrix.setIdentityM(identity, 0);
        }

        @Override
        public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            GLES20.glClearColor(0.46f, 0.66f, 0.82f, 1f);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glDepthFunc(GLES20.GL_LEQUAL);
            GLES20.glDisable(GLES20.GL_CULL_FACE);

            program = createProgram(vertexShader, fragmentShader);
            aPosition = GLES20.glGetAttribLocation(program, "aPosition");
            aNormal = GLES20.glGetAttribLocation(program, "aNormal");
            uMvp = GLES20.glGetUniformLocation(program, "uMvp");
            uModel = GLES20.glGetUniformLocation(program, "uModel");
            uColor = GLES20.glGetUniformLocation(program, "uColor");
        }

        @Override
        public void onSurfaceChanged(GL10 gl, int w, int h) {
            width = Math.max(1, w);
            height = Math.max(1, h);
            GLES20.glViewport(0, 0, width, height);
        }

        @Override
        public void onDrawFrame(GL10 gl) {
            synchronized (lock) {
                update();
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
                if (program == 0) return;
                GLES20.glUseProgram(program);

                float fov = aiming ? (currentSlot == 1 ? 27f : 48f) : 70f;
                setProjection(fov);

                float rad = (float) Math.toRadians(yaw);
                float eyeY = playerY + 1.65f;
                float lookY = (float) Math.tan(Math.toRadians(pitch));

                Matrix.setLookAtM(view, 0,
                        playerX, eyeY, playerZ,
                        playerX + (float) Math.sin(rad),
                        eyeY + lookY,
                        playerZ + (float) Math.cos(rad),
                        0f, 1f, 0f);

                Matrix.multiplyMM(vp, 0, projection, 0, view, 0);
                drawWorld();

                for (Bot b : bots) if (!b.dead) drawBot(b);
                drawEffects();

                if (!playerDead) {
                    GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
                    setProjection(65f);
                    Matrix.setIdentityM(view, 0);
                    Matrix.multiplyMM(vp, 0, projection, 0, view, 0);
                    drawHeldWeapon();
                }
            }
            hud.postInvalidateOnAnimation();
        }

        void setProjection(float fov) {
            Matrix.perspectiveM(projection, 0, fov,
                    width / (float) height, 0.06f, 150f);
        }

        void drawMesh(FloatBuffer mesh, int count, float[] parentMatrix,
                      float x, float y, float z,
                      float sx, float sy, float sz, int color) {
            Matrix.setIdentityM(local, 0);
            Matrix.translateM(local, 0, x, y, z);
            Matrix.scaleM(local, 0, sx, sy, sz);
            Matrix.multiplyMM(model, 0, parentMatrix, 0, local, 0);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
            GLES20.glUniform4f(uColor,
                    Color.red(color) / 255f,
                    Color.green(color) / 255f,
                    Color.blue(color) / 255f,
                    Color.alpha(color) / 255f);

            FloatBuffer positions = mesh.duplicate();
            positions.position(0);
            FloatBuffer normals = mesh.duplicate();
            normals.position(3);

            GLES20.glEnableVertexAttribArray(aPosition);
            GLES20.glEnableVertexAttribArray(aNormal);
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT,
                    false, 24, positions);
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT,
                    false, 24, normals);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
            GLES20.glDisableVertexAttribArray(aPosition);
            GLES20.glDisableVertexAttribArray(aNormal);
        }

        void box(float x, float y, float z, float w, float h, float d, int color) {
            drawMesh(cubeBuffer, cubeVertexCount, identity,
                    x, y, z, w, h, d, color);
        }

        void boxLocal(float[] p, float x, float y, float z,
                      float w, float h, float d, int color) {
            drawMesh(cubeBuffer, cubeVertexCount, p,
                    x, y, z, w, h, d, color);
        }

        void cylinderZ(float[] p, float x, float y, float z,
                       float radius, float length, int color) {
            drawMesh(cylinderBuffer, cylinderVertexCount, p,
                    x, y, z, radius * 2f, radius * 2f, length, color);
        }

        void drawLine(float x1, float y1, float z1,
                      float x2, float y2, float z2, int color) {
            lineBuffer.clear();
            lineBuffer.put(x1).put(y1).put(z1).put(0f).put(1f).put(0f);
            lineBuffer.put(x2).put(y2).put(z2).put(0f).put(1f).put(0f);
            lineBuffer.position(0);

            Matrix.setIdentityM(model, 0);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
            GLES20.glUniform4f(uColor,
                    Color.red(color) / 255f,
                    Color.green(color) / 255f,
                    Color.blue(color) / 255f, 1f);

            FloatBuffer pos = lineBuffer.duplicate();
            pos.position(0);
            FloatBuffer norm = lineBuffer.duplicate();
            norm.position(3);

            GLES20.glEnableVertexAttribArray(aPosition);
            GLES20.glEnableVertexAttribArray(aNormal);
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 24, pos);
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, norm);
            GLES20.glLineWidth(2.5f);
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, 2);
            GLES20.glDisableVertexAttribArray(aPosition);
            GLES20.glDisableVertexAttribArray(aNormal);
        }

        void drawWorld() {
            box(40, -0.2f, 40, 80, 0.4f, 80, 0xFF68756A);
            box(40, 0.015f, 40, 14, 0.03f, 78, 0xFF555C62);
            box(40, 0.025f, 40, 78, 0.03f, 10, 0xFF555C62);

            for (int i = 4; i < 78; i += 6) {
                box(40, 0.05f, i, 0.15f, 0.02f, 2.4f, 0xFFDDD9B8);
            }

            box(40, 1.5f, 0, 80, 3, 0.5f, 0xFF888888);
            box(40, 1.5f, 80, 80, 3, 0.5f, 0xFF888888);
            box(0, 1.5f, 40, 0.5f, 3, 80, 0xFF888888);
            box(80, 1.5f, 40, 0.5f, 3, 80, 0xFF888888);

            for (Wall w : walls) {
                float cx = w.x + w.w / 2f;
                float cz = w.z + w.d / 2f;
                box(cx, w.h / 2f, cz, w.w, w.h, w.d, w.color);
                box(cx, w.h + 0.1f, cz,
                        w.w + 0.25f, 0.2f, w.d + 0.25f, 0xFF404A52);

                if (w.h >= 5f) {
                    for (float x = w.x + 1.5f; x < w.x + w.w - 1f; x += 3f) {
                        box(x, w.h - 1.5f, w.z - 0.03f,
                                1.4f, 1.3f, 0.08f, 0xFF304D63);
                        box(x, w.h - 1.5f, w.z + w.d + 0.03f,
                                1.4f, 1.3f, 0.08f, 0xFF304D63);
                    }
                }
            }

            box(40, 0.04f, 72, 12, 0.04f, 6, 0xFF386E9B);
            box(40, 0.04f, 8, 12, 0.04f, 6, 0xFF9B4848);
        }

        void drawBot(Bot b) {
            Matrix.setIdentityM(parent, 0);
            Matrix.translateM(parent, 0, b.x, 0, b.z);
            Matrix.rotateM(parent, 0, b.angle, 0, 1, 0);

            int uniform = b.enemy ? 0xFFAA4545 : 0xFF326BA6;
            float step = (float) Math.sin(b.phase * 5f) * 0.08f;

            boxLocal(parent, -0.19f, 0.42f, step, 0.27f, 0.84f, 0.3f, 0xFF30373D);
            boxLocal(parent, 0.19f, 0.42f, -step, 0.27f, 0.84f, 0.3f, 0xFF30373D);
            boxLocal(parent, -0.19f, 0.1f, 0.08f, 0.3f, 0.2f, 0.45f, 0xFF161C22);
            boxLocal(parent, 0.19f, 0.1f, 0.08f, 0.3f, 0.2f, 0.45f, 0xFF161C22);
            boxLocal(parent, 0, 1.15f, 0, 0.7f, 0.72f, 0.4f, uniform);
            boxLocal(parent, 0, 1.17f, 0.24f, 0.52f, 0.53f, 0.12f, 0xFF4B5357);
            boxLocal(parent, -0.46f, 1.17f, 0.13f, 0.23f, 0.5f, 0.25f, uniform);
            boxLocal(parent, 0.46f, 1.17f, 0.13f, 0.23f, 0.5f, 0.25f, uniform);
            boxLocal(parent, 0, 1.72f, 0, 0.4f, 0.42f, 0.38f, 0xFFC9A58A);
            boxLocal(parent, 0, 1.91f, 0, 0.46f, 0.22f, 0.45f, 0xFF323D46);
            boxLocal(parent, 0, 1.77f, 0.21f, 0.38f, 0.11f, 0.06f, 0xFF17232C);

            // AI 手持武器
            boxLocal(parent, 0.28f, 1.23f, 0.48f, 0.16f, 0.18f, 0.72f, 0xFF252C34);
            boxLocal(parent, 0.28f, 1.23f, 0.93f, 0.08f, 0.08f, 0.28f, 0xFF11171D);

            // 头顶血条
            boxLocal(parent, 0, 2.22f, 0, 0.85f, 0.08f, 0.08f, 0xFF333333);
            float hp = clamp(b.hp / 100f, 0f, 1f);
            boxLocal(parent, -0.425f + 0.425f * hp, 2.22f, 0,
                    0.85f * hp, 0.09f, 0.09f, 0xFF49E67B);
        }

        void drawEffects() {
            for (Effect e : effects) {
                drawLine(e.x, e.y, e.z, e.tx, e.ty, e.tz,
                        e.enemy ? 0xFFFF7777 : 0xFFFFDF78);
            }
        }

        int weaponBaseColor(MainActivity.Weapon w) {
            String n = w.name == null ? "" : w.name.toUpperCase(Locale.ROOT);
            if (n.contains("黄金") || n.contains("GOLD")) return 0xFFFFC928;
            if (n.contains("北冰洋") || n.contains("冰") || n.contains("ICE")) return 0xFF83CFF5;
            if (n.contains("碧焰") || n.contains("蓝焰")) return 0xFF287FCB;
            if (n.contains("烈焰") || n.contains("赤焰")) return 0xFFC94A35;
            return host.metalColor(w.style);
        }

        int weaponAccentColor(MainActivity.Weapon w) {
            int i = Math.max(0, Math.min(MainActivity.COLORS.length - 1, w.grade));
            return MainActivity.COLORS[i];
        }

        void drawHeldWeapon() {
            MainActivity.Weapon w = weapons[currentSlot];
            if (w == null) return;

            int base = weaponBaseColor(w);
            int dark = 0xFF171D26;
            int accent = weaponAccentColor(w);

            float bob = (Math.abs(moveX) + Math.abs(moveY)) > 0.1f
                    ? (float) Math.sin(walkTime) * 0.025f : 0f;
            float ox = aiming ? 0f : 0.32f;
            float oy = aiming ? -0.23f : -0.38f;

            float reloadProgress = 0f;
            if (reloadUntil[currentSlot] != 0L) {
                reloadProgress = 1f - clamp(
                        (reloadUntil[currentSlot] - SystemClock.uptimeMillis()) /
                                (float) Math.max(1, w.reloadTime), 0f, 1f);
            }
            float swing = (float) Math.sin(reloadProgress * Math.PI);

            Matrix.setIdentityM(parent, 0);
            Matrix.translateM(parent, 0, ox, oy + bob - swing * 0.08f,
                    -0.65f + recoil * 1.5f);
            Matrix.rotateM(parent, 0, swing * 28f, 1f, 0f, 0f);

            // 前臂与手套
            boxLocal(parent, 0.18f, -0.16f, 0.12f, 0.20f, 0.20f, 0.48f, 0xFF67715C);
            boxLocal(parent, -0.16f, -0.12f, -0.28f, 0.17f, 0.18f, 0.40f, 0xFF67715C);

            String n = w.name == null ? "" : w.name.toUpperCase(Locale.ROOT);
            if (w.type == MainActivity.KNIFE) {
                drawKnifeModel(parent, base, accent);
            } else if (w.type == MainActivity.PISTOL) {
                drawPistolModel(parent, base, dark, accent);
            } else if (w.type == MainActivity.SNIPER) {
                drawSniperModel(parent, base, dark, accent);
            } else if (n.contains("气锤") || n.contains("SHOTGUN")) {
                drawShotgunModel(parent, base, dark, accent);
            } else {
                drawRifleModel(parent, base, dark, accent, swing);
            }

            if (muzzleFlash > 0f && w.type != MainActivity.KNIFE) {
                float s = 0.8f + muzzleFlash * 4f;
                boxLocal(parent, 0, 0, -1.62f, 0.12f * s, 0.12f * s,
                        0.20f * s, 0xFFFFC54D);
                boxLocal(parent, 0, 0, -1.73f, 0.07f * s, 0.07f * s,
                        0.12f * s, 0xFFFFF1B2);
            }
        }

        void drawRifleModel(float[] p, int base, int dark, int accent, float swing) {
            // 枪托
            boxLocal(p, 0, 0, 0.27f, 0.20f, 0.18f, 0.48f, base);
            boxLocal(p, 0, 0, 0.49f, 0.22f, 0.22f, 0.08f, dark);
            // 机匣
            boxLocal(p, 0, 0, -0.17f, 0.23f, 0.19f, 0.48f, base);
            boxLocal(p, 0, 0.105f, -0.17f, 0.21f, 0.035f, 0.43f, accent);
            // 护木和散热槽
            boxLocal(p, 0, 0, -0.53f, 0.22f, 0.19f, 0.42f, blendColor(base, dark, 0.22f));
            for (int i = 0; i < 4; i++) {
                boxLocal(p, 0.115f, -0.01f, -0.40f - i * 0.075f,
                        0.015f, 0.10f, 0.025f, dark);
            }
            // 枪管、枪口
            cylinderZ(p, 0, 0, -0.70f, 0.035f, 0.95f, dark);
            cylinderZ(p, 0, 0, -1.57f, 0.052f, 0.12f, 0xFF10151D);
            cylinderZ(p, 0, 0, -1.53f, 0.058f, 0.035f, accent);
            // 弹匣：换弹时下移
            float drop = swing * 0.14f;
            boxLocal(p, 0, -0.22f - drop, -0.18f, 0.16f, 0.37f, 0.22f, dark);
            boxLocal(p, 0, -0.405f - drop, -0.18f, 0.17f, 0.035f, 0.23f, 0xFF252C34);
            // 握把、扳机、导轨
            boxLocal(p, 0.07f, -0.22f, 0.05f, 0.14f, 0.32f, 0.16f, dark);
            boxLocal(p, 0, -0.12f, -0.10f, 0.16f, 0.035f, 0.12f, 0xFF10151D);
            boxLocal(p, 0, -0.17f, -0.10f, 0.025f, 0.10f, 0.025f, 0xFFB8C0C8);
            boxLocal(p, 0, 0.14f, -0.17f, 0.18f, 0.035f, 0.52f, dark);
            boxLocal(p, 0, 0.20f, -0.10f, 0.06f, 0.10f, 0.07f, dark);
            boxLocal(p, 0, 0.20f, -0.96f, 0.06f, 0.10f, 0.07f, dark);
            boxLocal(p, 0.125f, 0.02f, -0.20f, 0.018f, 0.055f, 0.22f, accent);
        }

        void drawSniperModel(float[] p, int base, int dark, int accent) {
            boxLocal(p, 0, 0, 0.30f, 0.22f, 0.20f, 0.62f, base);
            boxLocal(p, 0, 0, 0.59f, 0.24f, 0.24f, 0.08f, dark);
            boxLocal(p, 0, 0, -0.18f, 0.25f, 0.22f, 0.48f, base);
            boxLocal(p, 0, -0.22f, -0.18f, 0.17f, 0.37f, 0.22f, dark);
            cylinderZ(p, 0, 0, -0.38f, 0.04f, 1.35f, dark);
            cylinderZ(p, 0, 0, -1.68f, 0.06f, 0.14f, 0xFF10151D);
            boxLocal(p, 0, 0.18f, -0.18f, 0.20f, 0.08f, 0.48f, dark);
            cylinderZ(p, 0, 0.22f, -0.12f, 0.09f, 0.55f, 0xFF252E3B);
            cylinderZ(p, 0, 0.22f, -0.12f, 0.12f, 0.07f, accent);
            cylinderZ(p, 0, 0.22f, -0.62f, 0.12f, 0.07f, accent);
            boxLocal(p, -0.11f, -0.36f, -0.75f, 0.045f, 0.42f, 0.045f, dark);
            boxLocal(p, 0.11f, -0.36f, -0.75f, 0.045f, 0.42f, 0.045f, dark);
        }

        void drawPistolModel(float[] p, int base, int dark, int accent) {
            boxLocal(p, 0, 0.02f, -0.10f, 0.20f, 0.17f, 0.42f, base);
            boxLocal(p, 0, 0.12f, -0.10f, 0.18f, 0.035f, 0.40f, accent);
            cylinderZ(p, 0, 0.02f, -0.30f, 0.035f, 0.45f, dark);
            cylinderZ(p, 0, 0.02f, -0.72f, 0.05f, 0.08f, 0xFF10151D);
            boxLocal(p, 0.02f, -0.19f, 0.08f, 0.17f, 0.42f, 0.22f, dark);
            boxLocal(p, 0, -0.08f, -0.04f, 0.18f, 0.035f, 0.15f, dark);
            boxLocal(p, 0, 0.15f, -0.34f, 0.045f, 0.08f, 0.045f, accent);
        }

        void drawKnifeModel(float[] p, int base, int accent) {
            boxLocal(p, 0, 0, 0.18f, 0.15f, 0.15f, 0.38f, 0xFF252A31);
            for (int i = 0; i < 4; i++) {
                boxLocal(p, 0.08f, 0, 0.06f + i * 0.07f,
                        0.018f, 0.17f, 0.025f, accent);
            }
            boxLocal(p, 0, 0, -0.04f, 0.25f, 0.06f, 0.07f, accent);
            boxLocal(p, 0, 0, -0.42f, 0.14f, 0.055f, 0.70f, base);
            boxLocal(p, 0, -0.035f, -0.42f, 0.13f, 0.018f, 0.68f, 0xFFE4EDF5);
            boxLocal(p, 0, 0, -0.79f, 0.035f, 0.045f, 0.10f, 0xFFDDE6EE);
        }

        void drawShotgunModel(float[] p, int base, int dark, int accent) {
            boxLocal(p, 0, 0, 0.25f, 0.22f, 0.18f, 0.55f, dark);
            boxLocal(p, 0, 0, -0.18f, 0.24f, 0.24f, 0.52f, base);
            cylinderZ(p, 0, 0.02f, -0.40f, 0.065f, 1.0f, dark);
            cylinderZ(p, 0, 0.02f, -1.35f, 0.085f, 0.12f, accent);
            cylinderZ(p, 0, -0.12f, -0.40f, 0.035f, 0.82f, 0xFF555D64);
            boxLocal(p, 0, -0.22f, -0.15f, 0.17f, 0.30f, 0.22f, dark);
            boxLocal(p, 0, 0.17f, -0.15f, 0.17f, 0.05f, 0.48f, dark);
        }

        int blendColor(int a, int b, float t) {
            t = clamp(t, 0f, 1f);
            int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
            int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
            int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
            return Color.rgb(r, g, bl);
        }

        FloatBuffer createCube() {
            ArrayList<Float> data = new ArrayList<>();
            addFace(data, new float[]{-0.5f,-0.5f,0.5f},
                    new float[]{0.5f,-0.5f,0.5f},
                    new float[]{0.5f,0.5f,0.5f},
                    new float[]{-0.5f,0.5f,0.5f}, 0,0,1);
            addFace(data, new float[]{0.5f,-0.5f,-0.5f},
                    new float[]{-0.5f,-0.5f,-0.5f},
                    new float[]{-0.5f,0.5f,-0.5f},
                    new float[]{0.5f,0.5f,-0.5f}, 0,0,-1);
            addFace(data, new float[]{0.5f,-0.5f,0.5f},
                    new float[]{0.5f,-0.5f,-0.5f},
                    new float[]{0.5f,0.5f,-0.5f},
                    new float[]{0.5f,0.5f,0.5f}, 1,0,0);
            addFace(data, new float[]{-0.5f,-0.5f,-0.5f},
                    new float[]{-0.5f,-0.5f,0.5f},
                    new float[]{-0.5f,0.5f,0.5f},
                    new float[]{-0.5f,0.5f,-0.5f}, -1,0,0);
            addFace(data, new float[]{-0.5f,0.5f,0.5f},
                    new float[]{0.5f,0.5f,0.5f},
                    new float[]{0.5f,0.5f,-0.5f},
                    new float[]{-0.5f,0.5f,-0.5f}, 0,1,0);
            addFace(data, new float[]{-0.5f,-0.5f,-0.5f},
                    new float[]{0.5f,-0.5f,-0.5f},
                    new float[]{0.5f,-0.5f,0.5f},
                    new float[]{-0.5f,-0.5f,0.5f}, 0,-1,0);
            return toBuffer(data);
        }

        FloatBuffer createCylinder(int segments) {
            ArrayList<Float> data = new ArrayList<>();
            for (int i = 0; i < segments; i++) {
                double a0 = 2.0 * Math.PI * i / segments;
                double a1 = 2.0 * Math.PI * (i + 1) / segments;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float[] p0 = {c0 * 0.5f, s0 * 0.5f, 0f};
                float[] p1 = {c0 * 0.5f, s0 * 0.5f, -1f};
                float[] p2 = {c1 * 0.5f, s1 * 0.5f, -1f};
                float[] p3 = {c1 * 0.5f, s1 * 0.5f, 0f};
                float[] n0 = {c0, s0, 0f}, n1 = {c1, s1, 0f};
                addVertex(data, p0, n0); addVertex(data, p1, n0); addVertex(data, p2, n1);
                addVertex(data, p0, n0); addVertex(data, p2, n1); addVertex(data, p3, n1);
                float[] center0 = {0f,0f,0f}, center1 = {0f,0f,-1f};
                float[] cap0 = {0f,0f,1f}, cap1 = {0f,0f,-1f};
                addVertex(data, center0, cap0); addVertex(data, p3, cap0); addVertex(data, p0, cap0);
                addVertex(data, center1, cap1); addVertex(data, p1, cap1); addVertex(data, p2, cap1);
            }
            return toBuffer(data);
        }

        void addFace(ArrayList<Float> d, float[] a, float[] b, float[] c,
                     float[] e, float nx, float ny, float nz) {
            float[] n = {nx, ny, nz};
            addVertex(d, a, n); addVertex(d, b, n); addVertex(d, c, n);
            addVertex(d, a, n); addVertex(d, c, n); addVertex(d, e, n);
        }

        void addVertex(ArrayList<Float> d, float[] p, float[] n) {
            d.add(p[0]); d.add(p[1]); d.add(p[2]);
            d.add(n[0]); d.add(n[1]); d.add(n[2]);
        }

        FloatBuffer toBuffer(ArrayList<Float> data) {
            ByteBuffer bb = ByteBuffer.allocateDirect(data.size() * 4)
                    .order(ByteOrder.nativeOrder());
            FloatBuffer fb = bb.asFloatBuffer();
            for (Float f : data) fb.put(f);
            fb.position(0);
            return fb;
        }

        int compileShader(int type, String source) {
            int shader = GLES20.glCreateShader(type);
            GLES20.glShaderSource(shader, source);
            GLES20.glCompileShader(shader);
            int[] status = new int[1];
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
            if (status[0] == 0) {
                String error = GLES20.glGetShaderInfoLog(shader);
                GLES20.glDeleteShader(shader);
                throw new RuntimeException("QZKING shader compile failed: " + error);
            }
            return shader;
        }

        int createProgram(String vs, String fs) {
            int vertex = compileShader(GLES20.GL_VERTEX_SHADER, vs);
            int fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fs);
            int p = GLES20.glCreateProgram();
            GLES20.glAttachShader(p, vertex);
            GLES20.glAttachShader(p, fragment);
            GLES20.glLinkProgram(p);
            int[] status = new int[1];
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0);
            if (status[0] == 0) {
                String error = GLES20.glGetProgramInfoLog(p);
                GLES20.glDeleteProgram(p);
                throw new RuntimeException("QZKING program link failed: " + error);
            }
            GLES20.glDeleteShader(vertex);
            GLES20.glDeleteShader(fragment);
            return p;
        }
    }

    // =========================================================
    // HUD 与触控
    // =========================================================

    class HUD extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float w, h, unit = 1f;
        int joyId = -1, aimId = -1, fireId = -1;
        float lastAimX, lastAimY;

        HUD() {
            super(host);
            setFocusable(true);
        }

        void text(Canvas c, String s, float x, float y, float size, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setTextSize(size);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText(s, x, y, p);
        }

        void panel(Canvas c, float x, float y, float width, float height, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawRoundRect(x, y, x + width, y + height, 9, 9, p);
        }

        void button(Canvas c, float x, float y, float r, String name, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawCircle(x, y, r, p);
            p.setColor(Color.WHITE);
            p.setTextSize(14);
            c.drawText(name, x - p.measureText(name) / 2f, y + 5, p);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            unit = Math.max(0.5f, getHeight() / 400f);
            w = getWidth() / unit;
            h = getHeight() / unit;
            c.save();
            c.scale(unit, unit);

            synchronized (lock) {
                drawStatus(c);
                drawMinimap(c);
                drawControls(c);
                drawCrosshair(c);

                if (damageFlash > 0f) {
                    p.setColor(Color.argb((int) (damageFlash * 130f), 255, 0, 0));
                    c.drawRect(0, 0, w, h, p);
                }

                if (playerDead) {
                    panel(c, w / 2f - 110, h / 2f - 40, 220, 80, 0xCC101827);
                    String message = elimination() ? "等待本回合结束" : "等待复活";
                    text(c, message, w / 2f - 65, h / 2f + 5, 20, Color.WHITE);
                }
            }
            c.restore();
        }

        void drawStatus(Canvas c) {
            panel(c, 8, 8, 140, 66, 0xBB101827);
            text(c, "HP " + playerHP, 16, 29, 19, 0xFF56F58C);
            text(c, "护甲 " + playerArmor, 16, 49, 14, 0xFF58CFFF);
            panel(c, 16, 57, 120, 6, 0xFF333333);
            panel(c, 16, 57, 120 * playerHP / 100f, 6, 0xFF56F58C);

            panel(c, w / 2f - 110, 6, 220, 49, 0xCC101827);
            text(c, "BLUE " + blueScore, w / 2f - 98, 25, 17, 0xFF59C9FF);
            text(c, "RED " + redScore, w / 2f + 35, 25, 17, 0xFFFF6464);

            long seconds = (SystemClock.uptimeMillis() - startTime) / 1000L;
            String timer = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
            if (elimination()) timer = "回合 " + round + "  " + blueRounds + ":" + redRounds;
            text(c, timer, w / 2f - 35, 44, 13, Color.WHITE);
            text(c, "击杀 " + kills + "  死亡 " + deaths, 12, 91, 13, Color.WHITE);

            panel(c, w / 2f - 105, h - 52, 210, 45, 0xCC101827);
            String ammunition;
            if (currentSlot == 3) ammunition = "∞";
            else if (reloadUntil[currentSlot] != 0L) ammunition = "换弹中";
            else ammunition = ammo[currentSlot] + "/" + reserve[currentSlot];

            text(c, ammunition, w / 2f - 32, h - 33, 18, Color.WHITE);
            text(c, weapons[currentSlot].name, w / 2f - 75, h - 15, 13,
                    MainActivity.COLORS[weapons[currentSlot].grade]);
        }

        void drawMinimap(Canvas c) {
            float size = 100f;
            float x = w - size - 12f;
            float y = 48f;
            float scale = size / MAP_SIZE;

            panel(c, x, y, size, size, 0xBB101827);
            p.setColor(0xFF71818D);
            for (Wall wall : walls) {
                c.drawRect(x + wall.x * scale, y + wall.z * scale,
                        x + (wall.x + wall.w) * scale,
                        y + (wall.z + wall.d) * scale, p);
            }

            for (Bot b : bots) {
                if (b.dead) continue;
                p.setColor(b.enemy ? 0xFFFF5555 : 0xFF4CBFFF);
                c.drawCircle(x + b.x * scale, y + b.z * scale, 2.5f, p);
            }

            p.setColor(0xFF52FF91);
            c.drawCircle(x + playerX * scale, y + playerZ * scale, 3.5f, p);
        }

        void drawControls(Canvas c) {
            float jx = 65f, jy = h - 70f;
            p.setColor(0x557DA7C8);
            c.drawCircle(jx, jy, 51, p);
            p.setColor(0xAAC9E7FF);
            c.drawCircle(jx + moveX * 33f, jy - moveY * 33f, 19, p);

            button(c, w - 48, h - 47, 35, "射击", 0xCCBC3F3F);
            button(c, w - 48, h - 120, 27, "换弹", 0xBB355779);
            button(c, w - 115, h - 48, 27, "开镜",
                    aiming ? 0xCC278EAD : 0xBB355779);
            button(c, w - 115, h - 112, 27, "跳跃", 0xBB355779);
            button(c, 145, h - 40, 26, "冲刺",
                    sprinting ? 0xCC229D68 : 0xBB355779);

            String[] names = {"步枪", "狙击", "手枪", "刀"};
            for (int i = 0; i < 4; i++) {
                float x = w - 180 + i * 43;
                panel(c, x, 7, 39, 29,
                        i == currentSlot ? 0xDD168DCC : 0xBB30465D);
                text(c, names[i], x + 6, 26, 12, Color.WHITE);
            }
            button(c, 174, 25, 17, "退", 0xBB40566D);
        }

        void drawCrosshair(Canvas c) {
            float cx = w / 2f, cy = h / 2f;
            if (aiming && currentSlot == 1) {
                float r = h * 0.43f;
                Path mask = new Path();
                mask.addRect(0, 0, w, h, Path.Direction.CW);
                mask.addCircle(cx, cy, r, Path.Direction.CCW);
                mask.setFillType(Path.FillType.EVEN_ODD);
                p.setColor(0xDD000000);
                c.drawPath(mask, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3);
                p.setColor(Color.BLACK);
                c.drawCircle(cx, cy, r, p);
                c.drawLine(cx - r, cy, cx + r, cy, p);
                c.drawLine(cx, cy - r, cx, cy + r, p);
                p.setStyle(Paint.Style.FILL);
            } else {
                p.setColor(Color.WHITE);
                p.setStrokeWidth(1.8f);
                c.drawLine(cx - 12, cy, cx - 4, cy, p);
                c.drawLine(cx + 4, cy, cx + 12, cy, p);
                c.drawLine(cx, cy - 12, cx, cy - 4, p);
                c.drawLine(cx, cy + 4, cx, cy + 12, p);
                c.drawCircle(cx, cy, 1.5f, p);
            }
        }

        boolean near(float x, float y, float cx, float cy, float radius) {
            return distance(x, y, cx, cy) <= radius;
        }

        void joystick(float x, float y) {
            float dx = x - 65f;
            float dy = y - (h - 70f);
            float length = (float) Math.hypot(dx, dy);
            if (length > 40f) {
                dx *= 40f / length;
                dy *= 40f / length;
            }
            moveX = dx / 40f;
            moveY = -dy / 40f;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            synchronized (lock) {
                int action = e.getActionMasked();
                int index = e.getActionIndex();

                if (action == MotionEvent.ACTION_CANCEL) {
                    joyId = aimId = fireId = -1;
                    moveX = moveY = 0f;
                    firing = false;
                    return true;
                }

                int id = e.getPointerId(index);
                float x = e.getX(index) / unit;
                float y = e.getY(index) / unit;

                if (action == MotionEvent.ACTION_DOWN ||
                        action == MotionEvent.ACTION_POINTER_DOWN) {
                    if (near(x, y, 174, 25, 22)) {
                        pauseMenu();
                        return true;
                    }
                    if (!active || playerDead) return true;

                    if (y < 40 && x > w - 185) {
                        int slot = (int) ((x - w + 180) / 43);
                        switchWeapon(slot);
                    } else if (near(x, y, w - 48, h - 47, 42)) {
                        fireId = id;
                        firing = true;
                        shoot(SystemClock.uptimeMillis());
                    } else if (near(x, y, w - 48, h - 120, 30)) {
                        reload();
                    } else if (near(x, y, w - 115, h - 48, 30)) {
                        aiming = !aiming;
                    } else if (near(x, y, w - 115, h - 112, 30)) {
                        jump();
                    } else if (near(x, y, 145, h - 40, 30)) {
                        sprinting = !sprinting;
                    } else if (x < w * 0.3f && y > h * 0.55f && joyId == -1) {
                        joyId = id;
                        joystick(x, y);
                    } else if (aimId == -1) {
                        aimId = id;
                        lastAimX = x;
                        lastAimY = y;
                    }
                    return true;
                }

                if (action == MotionEvent.ACTION_MOVE) {
                    for (int i = 0; i < e.getPointerCount(); i++) {
                        int pointer = e.getPointerId(i);
                        float px = e.getX(i) / unit;
                        float py = e.getY(i) / unit;

                        if (pointer == joyId) joystick(px, py);
                        if (pointer == aimId) {
                            float sensitivity = aiming ? 0.15f : 0.32f;
                            yaw -= (px - lastAimX) * sensitivity;
                            pitch = clamp(pitch - (py - lastAimY) * sensitivity, -70f, 70f);
                            lastAimX = px;
                            lastAimY = py;
                        }
                    }
                    return true;
                }

                if (action == MotionEvent.ACTION_UP ||
                        action == MotionEvent.ACTION_POINTER_UP) {
                    if (id == joyId) {
                        joyId = -1;
                        moveX = moveY = 0f;
                    }
                    if (id == aimId) aimId = -1;
                    if (id == fireId) {
                        fireId = -1;
                        firing = false;
                    }
                    return true;
                }
                return true;
            }
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }
    }

    // =========================================================
    // 暂停、生命周期
    // =========================================================

    void pauseMenu() {
        active = false;
        firing = false;
        moveX = moveY = 0f;

        new AlertDialog.Builder(host)
                .setTitle("游戏暂停")
                .setItems(new String[]{"继续游戏", "重新开始", "返回大厅"},
                        (d, which) -> {
                            synchronized (lock) {
                                if (which == 0) {
                                    active = true;
                                    lastTime = SystemClock.uptimeMillis();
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
                        lastTime = SystemClock.uptimeMillis();
                    }
                })
                .show();
    }

    void updateHUD() {
        if (hud != null) hud.postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        active = false;
        firing = false;
        if (surface != null) surface.onPause();
        super.onDetachedFromWindow();
    }
}
