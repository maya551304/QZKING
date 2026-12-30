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
 * QZKING V5.2 Tactical FPS Core
 * 保留 V5.1 MainActivity 接口、段位/计分/弹药/HUD/触控；
 * 增加工业园区 3D 场景细节、战术掩体 AI、寻路绕障、命中反馈和镜头后坐力。
 */
public class GameView extends FrameLayout {

    static final String VERSION = "V5.8";
    String rifleRenderStatus = "";
    String handRenderStatus = "";
    String characterRenderStatus = "";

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
    final ArrayList<Shell> shells = new ArrayList<>();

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
    float viewRecoil = 0f;
    float hitMarkerTime = 0f;
    boolean hitMarkerKill = false;
    String killFeedMessage = "";
    long killFeedUntil = 0L;

    // V5.0 第一人称武器动画状态（0..1）
    float aimBlend = 0f;
    float sprintBlend = 0f;
    float weaponKick = 0f;
    float switchAnim = 0f;
    float knifeSwing = 0f;
    float idleTime = 0f;
    float lookSwayX = 0f, lookSwayY = 0f;

    final MainActivity.Weapon[] weapons = new MainActivity.Weapon[4];
    final int[] ammo = new int[4];
    final int[] reserve = new int[4];
    final long[] reloadUntil = new long[4];
    final long[] lastShot = new long[4];

    class Wall {
        float x, z, w, d, h;
        int color;
        // 0 = building, 1 = wooden/metal crate, 2 = low concrete barricade.
        int kind;

        Wall(float x, float z, float w, float d, float h, int color) {
            this(x, z, w, d, h, color, 0);
        }

        Wall(float x, float z, float w, float d, float h, int color, int kind) {
            this.x = x; this.z = z; this.w = w;
            this.d = d; this.h = h; this.color = color; this.kind = kind;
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
        // Lightweight tactical AI state machine.
        int aiState = 0; // 0 patrol, 1 engage, 2 move to cover, 3 hold cover.
        float thinkTimer = 0f;
        float memoryTimer = 0f;
        float lastKnownX, lastKnownZ;
        float patrolX, patrolZ;
        float coverX, coverZ;
        float coverTimer = 0f;
        float strafeSign = 1f;
        float hitFlash = 0f;
        boolean hasCover = false;
        // Render-only state; never read by AI decisions or hit detection.
        float visualLastX, visualLastZ, gaitPhase, gaitBlend, crouchBlend;
        float visualFire, deathAge, visualBarY;

        Bot(boolean enemy, int role) {
            this.enemy = enemy;
            this.role = role;
            speed = 2.1f + random.nextFloat();
            phase = random.nextFloat() * 6.28f;
            strafeSign = random.nextBoolean() ? 1f : -1f;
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

    // 第一人称弹壳：仅作视觉反馈，不参与命中判定。
    class Shell {
        float x, y, z;
        float vx, vy, vz;
        float spin;
        float life = 0.72f;

        Shell(float x, float y, float z,
              float vx, float vy, float vz) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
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
        // Main industrial buildings. The original spawn lanes remain open.
        walls.add(new Wall(15, 15, 12, 10, 7, 0xFF77838C));
        walls.add(new Wall(55, 15, 12, 10, 7, 0xFF9A8A76));
        walls.add(new Wall(15, 45, 11, 10, 5, 0xFF75898B));
        walls.add(new Wall(55, 45, 11, 10, 5, 0xFF898D96));
        walls.add(new Wall(35, 33, 10, 8, 4, 0xFF556A7A));
        walls.add(new Wall(7, 31, 5, 12, 3, 0xFF956446));
        walls.add(new Wall(68, 31, 5, 12, 3, 0xFF426F91));

        // Low cover: these objects are rendered as crates/barriers and also block movement.
        walls.add(new Wall(29, 25, 4, 3, 1.55f, 0xFF8B6544, 1));
        walls.add(new Wall(47, 25, 4, 3, 1.55f, 0xFF806044, 1));
        walls.add(new Wall(29, 48, 4, 3, 1.55f, 0xFF8B6544, 1));
        walls.add(new Wall(47, 48, 4, 3, 1.55f, 0xFF806044, 1));
        walls.add(new Wall(36, 19, 8, 1.5f, 1.15f, 0xFF777D80, 2));
        walls.add(new Wall(36, 59, 8, 1.5f, 1.15f, 0xFF777D80, 2));
        walls.add(new Wall(9, 39, 2, 3, 1.45f, 0xFF8A694B, 1));
        walls.add(new Wall(69, 39, 2, 3, 1.45f, 0xFF8A694B, 1));
        walls.add(new Wall(24, 37, 2.5f, 2.5f, 1.25f, 0xFF6C747A, 1));
        walls.add(new Wall(53, 37, 2.5f, 2.5f, 1.25f, 0xFF6C747A, 1));

        // Small low blocks near the outer lanes add alternate routes without sealing spawns.
        walls.add(new Wall(25, 8, 7, 3, 2, 0xFF777777, 2));
        walls.add(new Wall(46, 8, 7, 3, 2, 0xFF777777, 2));
        walls.add(new Wall(25, 68, 7, 2.5f, 1.3f, 0xFF777777, 2));
        walls.add(new Wall(48, 68, 7, 2.5f, 1.3f, 0xFF777777, 2));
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
        aimBlend = sprintBlend = weaponKick = switchAnim = knifeSwing = idleTime = 0f;
        lookSwayX = lookSwayY = 0f;
        viewRecoil = hitMarkerTime = 0f;
        hitMarkerKill = false;
        shells.clear();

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
        b.attackTimer = 0.7f + random.nextFloat() * 0.9f;
        b.angle = b.enemy ? 0f : 180f;
        b.aiState = 0;
        b.thinkTimer = 0.2f + random.nextFloat() * 0.5f;
        b.memoryTimer = 0f;
        b.lastKnownX = b.x;
        b.lastKnownZ = b.z;
        b.patrolX = 12f + random.nextFloat() * 56f;
        b.patrolZ = b.enemy ? 18f + random.nextFloat() * 25f
                : 38f + random.nextFloat() * 28f;
        b.coverTimer = 0f;
        b.hasCover = false;
        b.strafeSign = random.nextBoolean() ? 1f : -1f;
        b.hitFlash = 0f;
        b.phase = random.nextFloat() * 6.28f;
        b.visualLastX=b.x; b.visualLastZ=b.z; b.gaitPhase=b.phase;
        b.gaitBlend=b.crouchBlend=b.visualFire=b.deathAge=0f;
        b.visualBarY=2.0f;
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
        if (slot == currentSlot) return;
        currentSlot = slot;
        aiming = false;
        recoil = 0f;
        weaponKick = 0f;
        switchAnim = 1f;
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
        viewRecoil = Math.min(6.5f, viewRecoil + (knife ? 0.25f
                : (w.type == MainActivity.SNIPER ? 2.5f : 0.95f)));
        weaponKick = knife ? 0.38f : (w.type == MainActivity.SNIPER ? 1.0f : 0.78f);
        muzzleFlash = knife ? 0f : (w.type == MainActivity.SNIPER ? 0.12f : 0.085f);
        if (knife) {
            knifeSwing = 1f;
        } else {
            if (shells.size() >= 12) shells.remove(0);
            shells.add(new Shell(0.48f, -0.10f, -0.82f,
                    1.15f + random.nextFloat() * 0.55f,
                    1.15f + random.nextFloat() * 0.45f,
                    0.20f + random.nextFloat() * 0.25f));
        }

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
            hitMarkerTime = 0.22f;
            hitMarkerKill = target.hp <= w.damage;
            target.hitFlash = 0.18f;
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

            b.phase += dt;
            b.attackTimer -= dt;
            b.thinkTimer -= dt;
            b.memoryTimer = Math.max(0f, b.memoryTimer - dt);
            b.hitFlash = Math.max(0f, b.hitFlash - dt);
            b.coverTimer = Math.max(0f, b.coverTimer - dt);

            Bot targetBot = null;
            boolean targetPlayer = false;
            float tx = 0f, tz = 0f;
            float nearest = 9999f;

            // Red AI can detect the player; both teams also acquire the nearest opponent.
            if (b.enemy && !playerDead) {
                float d = distance(b.x, b.z, playerX, playerZ);
                if (d < 58f) {
                    nearest = d;
                    tx = playerX;
                    tz = playerZ;
                    targetPlayer = true;
                }
            }

            for (Bot other : bots) {
                if (other == b || other.dead || other.enemy == b.enemy) continue;
                float d = distance(b.x, b.z, other.x, other.z);
                if (d < nearest && d < 58f) {
                    nearest = d;
                    targetBot = other;
                    targetPlayer = false;
                    tx = other.x;
                    tz = other.z;
                }
            }

            boolean hasTarget = nearest < 9999f;
            boolean targetVisible = hasTarget && visible(b.x, b.z, tx, tz);

            if (hasTarget && targetVisible) {
                b.lastKnownX = tx;
                b.lastKnownZ = tz;
                b.memoryTimer = 4.2f;
            } else if (b.memoryTimer > 0f) {
                tx = b.lastKnownX;
                tz = b.lastKnownZ;
                hasTarget = true;
                targetVisible = false;
                nearest = distance(b.x, b.z, tx, tz);
            } else {
                hasTarget = false;
            }

            if (!hasTarget) {
                b.aiState = 0;
                if (distance(b.x, b.z, b.patrolX, b.patrolZ) < 1.8f
                        || b.thinkTimer <= 0f) {
                    b.patrolX = 8f + random.nextFloat() * 64f;
                    b.patrolZ = b.enemy ? 14f + random.nextFloat() * 34f
                            : 34f + random.nextFloat() * 40f;
                    b.thinkTimer = 1.2f + random.nextFloat() * 1.8f;
                }
                moveBotToward(b, b.patrolX, b.patrolZ, b.speed * 0.72f, dt);
                continue;
            }

            float dx = tx - b.x;
            float dz = tz - b.z;
            float d = Math.max(0.01f, nearest);
            float nx = dx / d;
            float nz = dz / d;
            b.angle = (float) Math.toDegrees(Math.atan2(nx, nz));

            boolean melee = mode == MainActivity.MODE_KNIFE || b.role == 4;
            float desired = melee ? 1.7f : (b.role == 1 ? 27f
                    : (b.role == 2 ? 16f : (b.role == 3 ? 11f : 9f)));

            // Low-health bots seek a real occluded point behind a map obstacle.
            if (!melee && b.hp < 34f && b.coverTimer <= 0f && b.aiState != 2
                    && b.aiState != 3 && targetVisible) {
                if (chooseBotCover(b, tx, tz)) {
                    b.aiState = 2;
                    b.coverTimer = 4.5f;
                }
            }

            if ((b.aiState == 2 || b.aiState == 3) && b.hasCover) {
                float coverDistance = distance(b.x, b.z, b.coverX, b.coverZ);
                if (coverDistance > 1.15f) {
                    b.aiState = 2;
                    moveBotToward(b, b.coverX, b.coverZ, b.speed * 1.05f, dt);
                    continue;
                }
                b.aiState = 3;
                // Hold cover briefly, then re-enter the fight or select another position.
                if (b.coverTimer <= 0f || (targetVisible && nearest < desired * 0.72f)) {
                    b.aiState = 1;
                    b.hasCover = false;
                } else {
                    if (targetVisible && nearest < (b.role == 1 ? 54f : 34f)) {
                        fireBot(b, targetBot, targetPlayer, tx, tz, nearest, melee);
                    }
                    continue;
                }
            }

            b.aiState = 1;
            if (!targetVisible || nearest > desired * 1.18f) {
                moveBotToward(b, tx, tz, b.speed * (b.role == 3 ? 1.12f : 1f), dt);
            } else if (nearest < desired * 0.62f && !melee) {
                moveBotVector(b, -nx, -nz, b.speed * 0.82f, dt);
            } else if (!melee) {
                // Controlled lateral movement prevents every bot from stacking in one line.
                float sideX = nz * b.strafeSign;
                float sideZ = -nx * b.strafeSign;
                float strafe = b.role == 1 ? 0.32f : 0.58f;
                moveBotVector(b, sideX, sideZ,
                        b.speed * 0.68f * strafe, dt);
                if (random.nextFloat() < dt * 0.10f) b.strafeSign *= -1f;
            }

            float attackRange = melee ? 2.3f : (b.role == 1 ? 56f : 36f);
            if (targetVisible && nearest < attackRange) {
                fireBot(b, targetBot, targetPlayer, tx, tz, nearest, melee);
            }
        }
    }

    void fireBot(Bot b, Bot targetBot, boolean targetPlayer,
                 float tx, float tz, float distanceToTarget, boolean melee) {
        if (b.attackTimer > 0f) return;
        b.attackTimer = melee ? 0.85f : (b.role == 1 ? 1.35f : 0.95f)
                + random.nextFloat() * 0.45f;

        b.visualFire = 1f;
        if (!melee) {
            effects.add(new Effect(b.x, 1.35f, b.z, tx, 1.25f, tz, b.enemy));
        }

        float tier = clamp(host.selectedTier, 0f, 4f);
        float distancePenalty = clamp(distanceToTarget / 90f, 0f, 0.30f);
        float accuracy = clamp(0.42f + tier * 0.075f
                + (b.role == 1 ? 0.10f : 0f) - distancePenalty, 0.22f, 0.88f);
        if (melee || random.nextFloat() < accuracy) {
            float damage = melee ? 17f : (b.role == 1 ? 10f : 7f) + tier * 1.8f;
            if (targetPlayer) {
                damagePlayer(damage);
            } else if (targetBot != null && !targetBot.dead) {
                targetBot.hp -= damage;
                targetBot.hitFlash = 0.16f;
                if (targetBot.hp <= 0f) killBot(targetBot, false);
            }
        }
    }

    boolean chooseBotCover(Bot b, float threatX, float threatZ) {
        float bestScore = Float.MAX_VALUE;
        float bestX = b.x, bestZ = b.z;
        boolean found = false;

        for (Wall wall : walls) {
            float cx = wall.x + wall.w * 0.5f;
            float cz = wall.z + wall.d * 0.5f;
            float pad = Math.max(wall.w, wall.d) * 0.5f + 1.0f;
            float[][] candidates = new float[][]{
                    {wall.x - 0.9f, cz}, {wall.x + wall.w + 0.9f, cz},
                    {cx, wall.z - 0.9f}, {cx, wall.z + wall.d + 0.9f}
            };
            for (float[] point : candidates) {
                float px = point[0], pz = point[1];
                if (blocked(px, pz, 0.72f)) continue;
                if (visible(threatX, threatZ, px, pz)) continue;
                float travel = distance(b.x, b.z, px, pz);
                if (travel > 22f) continue;
                float threatDistance = distance(threatX, threatZ, px, pz);
                float score = travel + threatDistance * 0.035f + pad * 0.01f;
                if (score < bestScore) {
                    bestScore = score;
                    bestX = px;
                    bestZ = pz;
                    found = true;
                }
            }
        }
        if (found) {
            b.coverX = bestX;
            b.coverZ = bestZ;
            b.hasCover = true;
        }
        return found;
    }

    void moveBotToward(Bot b, float tx, float tz, float speed, float dt) {
        float dx = tx - b.x;
        float dz = tz - b.z;
        float len = Math.max(0.001f, (float) Math.hypot(dx, dz));
        b.angle = (float) Math.toDegrees(Math.atan2(dx, dz));
        moveBotVector(b, dx / len, dz / len, speed, dt);
    }

    void moveBotVector(Bot b, float dx, float dz, float speed, float dt) {
        float separationX = 0f, separationZ = 0f;
        for (Bot other : bots) {
            if (other == b || other.dead) continue;
            float gap = distance(b.x, b.z, other.x, other.z);
            if (gap > 0.01f && gap < 1.45f) {
                separationX += (b.x - other.x) / gap * 0.72f;
                separationZ += (b.z - other.z) / gap * 0.72f;
            }
        }
        dx += separationX;
        dz += separationZ;
        float len = Math.max(0.001f, (float) Math.hypot(dx, dz));
        dx /= len;
        dz /= len;
        // Try direct movement, then progressively wider steering angles around obstacles.
        float[] angles = {0f, 0.70f, -0.70f, 1.35f, -1.35f, 2.35f, -2.35f};
        float bestX = b.x, bestZ = b.z;
        float bestScore = Float.MAX_VALUE;
        for (float angle : angles) {
            float c = (float) Math.cos(angle);
            float sn = (float) Math.sin(angle);
            float vx = dx * c - dz * sn;
            float vz = dx * sn + dz * c;
            float nx = b.x + vx * speed * dt;
            float nz = b.z + vz * speed * dt;
            if (blocked(nx, b.z, 0.58f) || blocked(nx, nz, 0.58f)) continue;
            float score = Math.abs(angle) * 0.55f;
            if (angle != 0f) score += 0.08f;
            if (score < bestScore) {
                bestScore = score;
                bestX = nx;
                bestZ = nz;
            }
        }
        if (bestScore < Float.MAX_VALUE) {
            b.x = bestX;
            b.z = bestZ;
        }
    }

    void killBot(Bot b, boolean byPlayer) {
        if (b.dead) return;
        b.dead = true;
        b.deathAge = 0f;
        b.respawnAt = SystemClock.uptimeMillis() + 2500L;
        hitMarkerTime = byPlayer ? 0.28f : hitMarkerTime;
        hitMarkerKill = byPlayer;
        killFeedMessage = byPlayer ? "YOU ELIMINATED ENEMY"
                : (b.enemy ? "BLUE TEAM ELIMINATED ENEMY" : "RED TEAM ELIMINATED ALLY");
        killFeedUntil = SystemClock.uptimeMillis() + 2200L;

        if (b.enemy) {
            blueScore++;
            if (byPlayer) {
                kills++;
                if (!training()) {
                    host.totalKills++;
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
            killFeedMessage = "YOU WERE ELIMINATED";
            killFeedUntil = SystemClock.uptimeMillis() + 2200L;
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
        if (gameFinished || training()) return;
        gameFinished = true;
        active = false;
        firing = false;

        post(() -> {
            int previousPoints = host.points;
            int previousCoins = host.economy.coins();
            host.recordMatchResult(victory);
            int pointDelta = host.points - previousPoints;
            int coinDelta = host.economy.coins() - previousCoins;
            String reward = "\n本局积分：" + (pointDelta >= 0 ? "+" : "") + pointDelta
                    + "\n本局金币：+" + coinDelta;

            new AlertDialog.Builder(host)
                    .setTitle(victory ? "战斗胜利" : "战斗失败")
                    .setMessage("击杀：" + kills +
                            "\n死亡：" + deaths +
                            "\n蓝队：" + blueScore +
                            "\n红队：" + redScore +
                            "\n段位：" + host.rankName() +
                            reward +
                            "\n当前积分：" + host.points +
                            "\n金币余额：" + host.economy.coins())
                    .setPositiveButton("返回大厅", (d, w) -> host.showMenu())
                    .setNegativeButton("重新开始", (d, w) -> {
                        synchronized (lock) { resetMatch(); }
                    })
                    .setOnCancelListener(d -> host.showMenu())
                    .show();
        });
    }

    boolean sniperScoped() {
        return !playerDead && aiming && weapons[currentSlot] != null
                && weapons[currentSlot].type == MainActivity.SNIPER;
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
        updateBotPresentation(dt);

        float blendStep = clamp(dt * 10f, 0f, 1f);
        aimBlend += ((aiming ? 1f : 0f) - aimBlend) * blendStep;
        sprintBlend += ((sprinting ? 1f : 0f) - sprintBlend) * clamp(dt * 8f, 0f, 1f);
        weaponKick = Math.max(0f, weaponKick - dt * 5.2f);
        switchAnim = Math.max(0f, switchAnim - dt * 3.2f);
        knifeSwing = Math.max(0f, knifeSwing - dt * 3.8f);
        idleTime += dt;
        float swayDecay = (float)Math.exp(-dt * 12f);
        lookSwayX *= swayDecay;
        lookSwayY *= swayDecay;

        for (int i = shells.size() - 1; i >= 0; i--) {
            Shell sh = shells.get(i);
            sh.life -= dt;
            sh.x += sh.vx * dt;
            sh.y += sh.vy * dt;
            sh.z += sh.vz * dt;
            sh.vy -= 4.8f * dt;
            sh.vx *= Math.max(0f, 1f - dt * 0.45f);
            sh.spin += dt * 980f;
            if (sh.life <= 0f) shells.remove(i);
        }

        recoil = Math.max(0f, recoil - dt * 1.6f);
        viewRecoil = Math.max(0f, viewRecoil - dt * 9.0f);
        hitMarkerTime = Math.max(0f, hitMarkerTime - dt);
        muzzleFlash = Math.max(0f, muzzleFlash - dt);
        damageFlash = Math.max(0f, damageFlash - dt);

        for (int i = effects.size() - 1; i >= 0; i--) {
            Effect e = effects.get(i);
            e.life -= dt;
            if (e.life <= 0f) effects.remove(i);
        }
        checkMatch();
    }

    /** Visual-only animation follows real displacement rather than elapsed time alone. */
    void updateBotPresentation(float dt) {
        float blend=1f-(float)Math.exp(-dt*10f);
        for (Bot b : bots) {
            float dx=b.x-b.visualLastX,dz=b.z-b.visualLastZ;
            float travel=(float)Math.hypot(dx,dz);
            b.visualLastX=b.x;b.visualLastZ=b.z;
            if(b.dead) {
                b.deathAge=Math.min(3f,b.deathAge+dt);
                b.gaitBlend+=(0-b.gaitBlend)*blend;
            } else {
                float speed=dt>0f && travel<1.5f?travel/dt:0f;
                float gait=clamp(speed/2.7f,0f,1f);
                b.gaitBlend+=(gait-b.gaitBlend)*blend;
                if(travel<1.5f)b.gaitPhase=(b.gaitPhase+travel*6.2831853f/1.05f)%6.2831853f;
            }
            float target=(b.aiState==2 || b.aiState==3)?1f:0f;
            b.crouchBlend+=(target-b.crouchBlend)*blend;
            b.visualFire=Math.max(0f,b.visualFire-dt*7f);
        }
    }

    // =========================================================
    // OpenGL ES 2.0 renderer
    // =========================================================

    class WorldRenderer implements GLSurfaceView.Renderer {

        int width = 1, height = 1;
        int program, aPosition, aNormal, uMvp, uModel, uColor, uCamera, uEmissive;
        FloatBuffer cubeBuffer, cylinderBuffer, coneBuffer, lineBuffer, knifeBladeBuffer;
        int cubeVertexCount = 36;
        int cylinderVertexCount = 0;
        int coneVertexCount = 0;
        int knifeBladeVertexCount = 0;

        // V5.1：真实 OBJ 手枪模型；V5.3：高细节 M4A1 OBJ 步枪模型。
        // GL 上下文重建时从 assets 重新加载，避免持有失效的 GPU 状态。
        WeaponObjModel.Model p01Model;
        WeaponObjModel.Model m4a1Model;
        WeaponObjModel.Model gloveModel;
        final ViewmodelPose handPose = new ViewmodelPose();
        ObjMaterialRenderer objRenderer;
        CharacterRenderer characterRenderer;
        final SoldierPose soldierPose = new SoldierPose();
        String m4a1RenderLabel = "";
        final float[] assetParent = new float[16];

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
                "varying vec3 vWorldPos;\n" +
                "void main(){\n" +
                " vec4 world=uModel*vec4(aPosition,1.0);\n" +
                " vWorldPos=world.xyz;\n" +
                " vNormal=normalize((uModel*vec4(aNormal,0.0)).xyz);\n" +
                " gl_Position=uMvp*vec4(aPosition,1.0);\n" +
                "}\n";

        // Blinn-Phong：柔和环境光 + 高光，令金属、枪管和瞄准镜更有体积感。
        final String fragmentShader =
                "precision mediump float;\n" +
                "uniform vec4 uColor;\n" +
                "uniform vec3 uCamera;\n" +
                "uniform float uEmissive;\n" +
                "varying vec3 vNormal;\n" +
                "varying vec3 vWorldPos;\n" +
                "void main(){\n" +
                " vec3 n=normalize(vNormal);\n" +
                " vec3 l=normalize(vec3(-0.45,0.85,0.55));\n" +
                " vec3 v=normalize(uCamera-vWorldPos);\n" +
                " vec3 h=normalize(l+v);\n" +
                " float diff=max(dot(n,l),0.0);\n" +
                " float spec=pow(max(dot(n,h),0.0),36.0);\n" +
                " float light=0.34+0.66*diff;\n" +
                " vec3 rgb=uColor.rgb*light+vec3(spec*0.20)+uColor.rgb*uEmissive;\n" +
                " float fog=clamp((length(uCamera-vWorldPos)-34.0)/92.0,0.0,0.62);\n" +
                " rgb=mix(rgb,vec3(0.46,0.66,0.82),fog);\n" +
                " gl_FragColor=vec4(rgb,uColor.a);\n" +
                "}\n";

        WorldRenderer() {
            cubeBuffer = createCube();
            cubeVertexCount = 36;
            cylinderBuffer = createCylinder(32);
            cylinderVertexCount = 32 * 12;
            coneBuffer = createCone(24);
            coneVertexCount = 24 * 6;
            knifeBladeBuffer = createKnifeBlade();
            knifeBladeVertexCount = knifeBladeBuffer.capacity() / 6;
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
            uCamera = GLES20.glGetUniformLocation(program, "uCamera");
            uEmissive = GLES20.glGetUniformLocation(program, "uEmissive");

            try {
                p01Model = WeaponObjModel.load(host, "weapons/pistol/p01.obj");
                android.util.Log.i("QZKING", "P-01 OBJ loaded: "
                        + p01Model.parts.size() + " material/object parts");
            } catch (Exception e) {
                p01Model = null;
                android.util.Log.e("QZKING", "P-01 OBJ load failed; using procedural fallback", e);
            }

            objRenderer = ObjMaterialRenderer.tryCreate(host);
            characterRenderer = CharacterRenderer.tryCreate(host);
            characterRenderStatus = characterRenderer != null ? "AI RIG+TEX 14J V2" : "AI FALLBACK";
            try {
                gloveModel = WeaponObjModel.load(host, "viewmodel/gloves.obj");
                boolean right = false, left = false, sleeve = false;
                for (WeaponObjModel.Part part : gloveModel.parts) {
                    right |= "Right".equals(part.objectName);
                    left |= "Support".equals(part.objectName);
                    sleeve |= "Sleeve".equals(part.objectName);
                }
                if (!right || !left || !sleeve) throw new IllegalStateException("Incomplete glove parts");
                android.util.Log.i("QZKING", "V5.6 gloves: " + gloveModel.triangleCount() + " tris");
            } catch (Exception e) {
                gloveModel = null;
                android.util.Log.e("QZKING", "Glove mesh unavailable; use legacy hands", e);
            }
            try {
                m4a1Model = WeaponObjModel.load(host, "weapons/rifle/m4a1.obj");
                m4a1RenderLabel = (objRenderer != null ? "OBJ+TEX " : "OBJ BASIC ")
                        + m4a1Model.triangleCount() + " tris";
                android.util.Log.i("QZKING", "V5.5 M4A1: " + m4a1RenderLabel);
            } catch (Exception e) {
                m4a1Model = null;
                m4a1RenderLabel = "M4 FALLBACK";
                android.util.Log.e("QZKING", "M4A1 OBJ load failed; using procedural fallback", e);
            }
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

                float targetFov = currentSlot == 1 ? 27f : 47f;
                float fov = 70f + (targetFov - 70f) * aimBlend;
                setProjection(fov);

                float rad = (float) Math.toRadians(yaw);
                float eyeY = playerY + 1.65f;
                float lookY = (float) Math.tan(Math.toRadians(pitch + viewRecoil));

                Matrix.setLookAtM(view, 0,
                        playerX, eyeY, playerZ,
                        playerX + (float) Math.sin(rad),
                        eyeY + lookY,
                        playerZ + (float) Math.cos(rad),
                        0f, 1f, 0f);

                Matrix.multiplyMM(vp, 0, projection, 0, view, 0);
                GLES20.glUniform3f(uCamera, playerX, eyeY, playerZ);
                drawWorld();

                if (characterRenderer != null) {
                    characterRenderer.begin(vp, playerX, eyeY, playerZ);
                    try {
                        for (Bot b : bots) {
                            // A short cosmetic fall, no corpse collision or scoring changes.
                            if (b.dead && b.deathAge >= 1.35f) continue;
                            boolean melee = mode == MainActivity.MODE_KNIFE || b.role == 4;
                            soldierPose.update(b.x,b.z,b.angle,b.phase,b.gaitPhase,b.gaitBlend,
                                    b.crouchBlend,b.visualFire,clamp(b.hitFlash/.18f,0f,1f),
                                    b.dead,b.deathAge,melee);
                            b.visualBarY=soldierPose.barY;
                            characterRenderer.draw(soldierPose,b.enemy,clamp(b.hitFlash/.18f,0f,1f),melee || b.dead);
                        }
                    } finally { characterRenderer.end(program); }
                    for (Bot b : bots) if (!b.dead) drawCharacterBar(b);
                } else {
                    for (Bot b : bots) if (!b.dead) drawBot(b);
                }
                drawEffects();

                rifleRenderStatus = "";
                handRenderStatus = "";
                // A scope is an unobstructed scene pass + HUD reticle.
                // Suppress ALL first-person geometry, including optics, hands and shells.
                if (!playerDead && !sniperScoped()) {
                    GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
                    setProjection(65f);
                    Matrix.setIdentityM(view, 0);
                    Matrix.multiplyMM(vp, 0, projection, 0, view, 0);
                    GLES20.glUniform3f(uCamera, 0f, 0f, 3f);
                    drawHeldWeapon();
                    drawShells();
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
            drawMeshEx(mesh, count, parentMatrix, x, y, z, sx, sy, sz, color, 0f);
        }

        void drawMeshEx(FloatBuffer mesh, int count, float[] parentMatrix,
                        float x, float y, float z,
                        float sx, float sy, float sz, int color, float emissive) {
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
            GLES20.glUniform1f(uEmissive, emissive);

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

        void boxLocalRot(float[] p, float x, float y, float z,
                         float w, float h, float d, int color,
                         float rx, float ry, float rz) {
            Matrix.setIdentityM(local, 0);
            Matrix.translateM(local, 0, x, y, z);
            if (rx != 0f) Matrix.rotateM(local, 0, rx, 1f, 0f, 0f);
            if (ry != 0f) Matrix.rotateM(local, 0, ry, 0f, 1f, 0f);
            if (rz != 0f) Matrix.rotateM(local, 0, rz, 0f, 0f, 1f);
            Matrix.scaleM(local, 0, w, h, d);
            Matrix.multiplyMM(model, 0, p, 0, local, 0);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
            GLES20.glUniform4f(uColor, Color.red(color) / 255f,
                    Color.green(color) / 255f, Color.blue(color) / 255f,
                    Color.alpha(color) / 255f);
            GLES20.glUniform1f(uEmissive, 0f);
            FloatBuffer positions = cubeBuffer.duplicate(); positions.position(0);
            FloatBuffer normals = cubeBuffer.duplicate(); normals.position(3);
            GLES20.glEnableVertexAttribArray(aPosition);
            GLES20.glEnableVertexAttribArray(aNormal);
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 24, positions);
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, normals);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cubeVertexCount);
            GLES20.glDisableVertexAttribArray(aPosition);
            GLES20.glDisableVertexAttribArray(aNormal);
        }

        void boxLocalGlow(float[] p, float x, float y, float z,
                          float w, float h, float d, int color, float glow) {
            drawMeshEx(cubeBuffer, cubeVertexCount, p,
                    x, y, z, w, h, d, color, glow);
        }

        void coneZ(float[] p, float x, float y, float z,
                   float radius, float length, int color, float glow) {
            drawMeshEx(coneBuffer, coneVertexCount, p,
                    x, y, z, radius * 2f, radius * 2f, length, color, glow);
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
            GLES20.glUniform1f(uEmissive, 0f);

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
            // Asphalt base, central road, concrete sidewalks and lane markings.
            box(40, -0.2f, 40, 80, 0.4f, 80, 0xFF59615F);
            box(40, 0.012f, 40, 9.5f, 0.025f, 80, 0xFF30383F);
            box(40, 0.014f, 40, 80, 0.025f, 8.5f, 0xFF343B40);
            box(40, 0.028f, 40, 1.0f, 0.018f, 80, 0xFFB9B28C);
            box(40, 0.030f, 40, 80, 0.018f, 0.85f, 0xFFB9B28C);

            // Concrete pads and subtle ground seams give the arena readable scale.
            for (int i = 8; i < 80; i += 8) {
                box(i, 0.025f, 40, 0.035f, 0.012f, 78, 0xFF68716E);
                box(40, 0.026f, i, 78, 0.012f, 0.035f, 0xFF68716E);
            }
            for (int z = 5; z < 78; z += 8) {
                box(40, 0.045f, z, 0.16f, 0.018f, 3.0f, 0xFFD8D0A9);
            }
            for (int x = 6; x < 78; x += 8) {
                box(x, 0.046f, 40, 3.0f, 0.018f, 0.14f, 0xFFD8D0A9);
            }

            // Perimeter walls and corner pillars.
            box(40, 1.65f, 0, 80, 3.3f, 0.55f, 0xFF747E83);
            box(40, 1.65f, 80, 80, 3.3f, 0.55f, 0xFF747E83);
            box(0, 1.65f, 40, 0.55f, 3.3f, 80, 0xFF747E83);
            box(80, 1.65f, 40, 0.55f, 3.3f, 80, 0xFF747E83);
            for (int i = 5; i < 80; i += 10) {
                box(i, 2.0f, 0.0f, 0.42f, 4.0f, 0.72f, 0xFF59646B);
                box(i, 2.0f, 80.0f, 0.42f, 4.0f, 0.72f, 0xFF59646B);
                box(0.0f, 2.0f, i, 0.72f, 4.0f, 0.42f, 0xFF59646B);
                box(80.0f, 2.0f, i, 0.72f, 4.0f, 0.42f, 0xFF59646B);
            }

            for (Wall wall : walls) {
                if (wall.kind == 1) drawCrate(wall);
                else if (wall.kind == 2) drawBarricade(wall);
                else drawBuilding(wall);
            }

            drawStreetLights();
            drawSpawnZones();
        }

        void drawBuilding(Wall wall) {
            float cx = wall.x + wall.w * 0.5f;
            float cz = wall.z + wall.d * 0.5f;
            box(cx, wall.h * 0.5f, cz, wall.w, wall.h, wall.d, wall.color);
            box(cx, wall.h + 0.10f, cz, wall.w + 0.38f, 0.20f,
                    wall.d + 0.38f, 0xFF39454D);
            box(cx, wall.h + 0.23f, cz, wall.w + 0.18f, 0.07f,
                    wall.d + 0.18f, 0xFF9AA2A5);

            // Front and rear industrial windows with dark frames and blue-grey glass.
            float windowY = Math.min(wall.h - 1.15f, Math.max(1.75f, wall.h * 0.62f));
            if (wall.h >= 3.0f && wall.w >= 5.0f) {
                int count = Math.max(1, (int) (wall.w / 3.2f));
                for (int i = 0; i < count; i++) {
                    float wx = wall.x + 1.6f + i * ((wall.w - 3.2f) / Math.max(1, count - 1));
                    box(wx, windowY, wall.z - 0.045f, 1.05f, 0.78f, 0.07f, 0xFF26333C);
                    box(wx, windowY, wall.z - 0.09f, 0.88f, 0.60f, 0.035f, 0xFF527B8A);
                    box(wx, windowY, wall.z + wall.d + 0.045f, 1.05f, 0.78f, 0.07f, 0xFF26333C);
                    box(wx, windowY, wall.z + wall.d + 0.09f, 0.88f, 0.60f, 0.035f, 0xFF527B8A);
                }
                // Main loading door on the front face.
                box(cx, 1.12f, wall.z - 0.07f, 1.45f, 2.18f, 0.10f, 0xFF303A43);
                box(cx, 1.12f, wall.z - 0.135f, 1.22f, 1.92f, 0.035f, 0xFF68777D);
                box(cx + 0.48f, 1.10f, wall.z - 0.17f, 0.045f, 0.12f, 0.025f, 0xFFD6B46B);
            }

            // Corner columns, roof ventilation units and service pipes.
            box(wall.x + 0.18f, wall.h * 0.5f, cz, 0.22f, wall.h, wall.d + 0.08f, 0xFF59656B);
            box(wall.x + wall.w - 0.18f, wall.h * 0.5f, cz,
                    0.22f, wall.h, wall.d + 0.08f, 0xFF59656B);
            if (wall.h >= 5.0f) {
                box(cx - wall.w * 0.22f, wall.h + 0.62f, cz,
                        1.7f, 0.78f, 1.25f, 0xFF46535A);
                box(cx - wall.w * 0.22f, wall.h + 1.04f, cz,
                        1.85f, 0.08f, 1.38f, 0xFF9AA1A4);
                box(cx + wall.w * 0.20f, wall.h + 0.34f, cz,
                        0.22f, 0.50f, 0.22f, 0xFF353F45);
            }
        }

        void drawCrate(Wall wall) {
            float cx = wall.x + wall.w * 0.5f;
            float cz = wall.z + wall.d * 0.5f;
            Matrix.setIdentityM(parent, 0);
            Matrix.translateM(parent, 0, cx, 0f, cz);
            int edge = 0xFF4B392B;
            boxLocal(parent, 0, wall.h * 0.5f, 0, wall.w, wall.h, wall.d, wall.color);
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    boxLocal(parent, sx * (wall.w * 0.46f), wall.h * 0.5f,
                            sz * (wall.d * 0.46f), 0.12f, wall.h + 0.08f, 0.12f, edge);
                }
            }
            for (float y = 0.22f; y < wall.h; y += 0.42f) {
                boxLocal(parent, 0, y, -wall.d * 0.51f,
                        wall.w * 0.88f, 0.055f, 0.045f, 0xFFB28A5B);
            }
            boxLocalRot(parent, 0, wall.h * 0.5f, -wall.d * 0.535f,
                    wall.w * 0.80f, 0.065f, 0.05f, edge, 0, 0, 24f);
            boxLocalRot(parent, 0, wall.h * 0.5f, -wall.d * 0.54f,
                    wall.w * 0.80f, 0.065f, 0.05f, edge, 0, 0, -24f);
            boxLocal(parent, 0, wall.h + 0.035f, 0,
                    wall.w + 0.08f, 0.07f, wall.d + 0.08f, 0xFFB18B60);
        }

        void drawBarricade(Wall wall) {
            float cx = wall.x + wall.w * 0.5f;
            float cz = wall.z + wall.d * 0.5f;
            box(cx, wall.h * 0.5f, cz, wall.w, wall.h, wall.d, wall.color);
            box(cx, wall.h + 0.06f, cz, wall.w + 0.12f, 0.12f,
                    wall.d + 0.12f, 0xFF4A5358);
            int strips = Math.max(2, (int) (wall.w / 1.4f));
            for (int i = 0; i < strips; i++) {
                float x = wall.x + 0.35f + i * ((wall.w - 0.7f) / Math.max(1, strips - 1));
                box(x, wall.h * 0.52f, wall.z - 0.025f,
                        0.24f, wall.h * 0.70f, 0.045f,
                        (i % 2 == 0) ? 0xFFD9B45D : 0xFF343C41);
            }
        }

        void drawStreetLights() {
            // 适当降低灯杆高度并改用灰蓝金属色，避免近距离视角下形成
            // 从屏幕上沿垂下的粗黑竖条；灯具仍保留作场景识别元素。
            float[][] points = {{6, 22}, {74, 22}, {6, 57}, {74, 57}};
            for (float[] point : points) {
                Matrix.setIdentityM(parent, 0);
                Matrix.translateM(parent, 0, point[0], 0f, point[1]);
                int pole = 0xFF59666F;
                boxLocal(parent, 0, 1.95f, 0, 0.105f, 3.9f, 0.105f, pole);
                boxLocal(parent, 0.42f, 3.78f, 0, 0.92f, 0.085f, 0.105f, pole);
                boxLocalGlow(parent, 0.86f, 3.72f, 0,
                        0.34f, 0.12f, 0.25f, 0xFFFFE5A0, 0.20f);
            }
        }

        void drawSpawnZones() {
            box(40, 0.052f, 6.0f, 15f, 0.025f, 0.12f, 0xFFB75B5B);
            box(40, 0.052f, 74.0f, 15f, 0.025f, 0.12f, 0xFF4A9BCB);
            box(40, 0.06f, 8.0f, 12f, 0.03f, 5f, 0x449B4848);
            box(40, 0.06f, 72.0f, 12f, 0.03f, 5f, 0x44386E9B);
        }

        /** Compact team/health markers, drawn with the existing world shader. */
        void drawCharacterBar(Bot b) {
            Matrix.setIdentityM(parent,0);
            Matrix.translateM(parent,0,b.x,b.visualBarY,b.z);
            // Billboard faces the player; depth testing still respects world geometry.
            float angle=(float)Math.toDegrees(Math.atan2(playerX-b.x,playerZ-b.z));
            Matrix.rotateM(parent,0,angle,0,1,0);
            boxLocal(parent,0,0,0,.53f,.046f,.018f,0xFF1F2931);
            float hp=clamp(b.hp/100f,0f,1f);
            boxLocal(parent,-.255f+.255f*hp,0,.014f,.51f*hp,.034f,.018f,0xFF55DB82);
            boxLocalGlow(parent,0,.085f,.014f,.12f,.037f,.019f,
                    b.enemy?0xFFFF6666:0xFF59C9FF,.12f);
        }

        void drawBot(Bot b) {
            Matrix.setIdentityM(parent, 0);
            Matrix.translateM(parent, 0, b.x, 0, b.z);
            Matrix.rotateM(parent, 0, b.angle, 0, 1, 0);

            int uniform = b.enemy ? 0xFFAA4545 : 0xFF326BA6;
            if (b.hitFlash > 0f) uniform = blendColor(uniform, 0xFFFFE1D6,
                    clamp(b.hitFlash / 0.18f, 0f, 1f) * 0.72f);
            float step = (float) Math.sin(b.phase * 5f) * 0.08f;
            float crouch = (b.aiState == 2 || b.aiState == 3) ? 0.78f : 1f;

            boxLocal(parent, -0.19f, 0.42f, step, 0.27f, 0.84f, 0.3f, 0xFF30373D);
            boxLocal(parent, 0.19f, 0.42f, -step, 0.27f, 0.84f, 0.3f, 0xFF30373D);
            boxLocal(parent, -0.19f, 0.1f, 0.08f, 0.3f, 0.2f, 0.45f, 0xFF161C22);
            boxLocal(parent, 0.19f, 0.1f, 0.08f, 0.3f, 0.2f, 0.45f, 0xFF161C22);
            boxLocal(parent, 0, 1.15f * crouch, 0, 0.7f, 0.72f * crouch, 0.4f, uniform);
            boxLocal(parent, 0, 1.17f * crouch, 0.24f, 0.52f, 0.53f * crouch, 0.12f, 0xFF4B5357);
            boxLocal(parent, -0.46f, 1.17f * crouch, 0.13f, 0.23f, 0.5f * crouch, 0.25f, uniform);
            boxLocal(parent, 0.46f, 1.17f * crouch, 0.13f, 0.23f, 0.5f * crouch, 0.25f, uniform);
            boxLocal(parent, 0, 1.72f * crouch, 0, 0.4f, 0.42f, 0.38f, 0xFFC9A58A);
            boxLocal(parent, 0, 1.91f * crouch, 0, 0.46f, 0.22f, 0.45f, 0xFF323D46);
            boxLocal(parent, 0, 1.77f * crouch, 0.21f, 0.38f, 0.11f, 0.06f, 0xFF17232C);

            // AI 手持武器
            boxLocal(parent, 0.28f, 1.23f, 0.48f, 0.16f, 0.18f, 0.72f, 0xFF252C34);
            boxLocal(parent, 0.28f, 1.23f, 0.93f, 0.08f, 0.08f, 0.28f, 0xFF11171D);

            // 头顶血条
            float barY = 2.22f * crouch;
            boxLocal(parent, 0, barY, 0, 0.85f, 0.08f, 0.08f, 0xFF333333);
            float hp = clamp(b.hp / 100f, 0f, 1f);
            boxLocal(parent, -0.425f + 0.425f * hp, barY, 0,
                    0.85f * hp, 0.09f, 0.09f, 0xFF49E67B);
            boxLocalGlow(parent, 0, barY + 0.16f, 0,
                    0.18f, 0.045f, 0.045f,
                    b.enemy ? 0xFFFF6666 : 0xFF59C9FF, 0.12f);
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

        float smooth(float a, float b, float x) {
            float t = clamp((x - a) / Math.max(0.0001f, b - a), 0f, 1f);
            return t * t * (3f - 2f * t);
        }

        float mix(float a, float b, float t) {
            return a + (b - a) * t;
        }

        int weaponFamily(MainActivity.Weapon w) {
            String n = w.name == null ? "" : w.name.toUpperCase(Locale.ROOT);
            if (n.contains("AK") || n.contains("47")) return 1;
            if (n.contains("G36")) return 2;
            if (n.contains("QBZ") || n.contains("95")) return 3;
            if (n.contains("RPK")) return 4;
            // V5.3：AR-01 从 M4A1 开始，后续依次为 AK、G36、QBZ、RPK。
            return Math.floorMod(Math.floorMod(w.style, 5) - 1, 5);
        }

        void drawHeldWeapon() {
            MainActivity.Weapon w = weapons[currentSlot];
            if (w == null) return;

            long now = SystemClock.uptimeMillis();
            float reloadProgress = 0f;
            if (reloadUntil[currentSlot] != 0L) {
                reloadProgress = 1f - clamp(
                        (reloadUntil[currentSlot] - now) /
                                (float) Math.max(1, w.reloadTime), 0f, 1f);
            }
            float reloadSwing = (float) Math.sin(reloadProgress * Math.PI);
            float moveAmount = clamp((float)Math.hypot(moveX, moveY), 0f, 1f);
            int base = weaponBaseColor(w);
            int dark = 0xFF171D26;
            int accent = weaponAccentColor(w);
            String n = w.name == null ? "" : w.name.toUpperCase(Locale.ROOT);
            boolean shotgun = n.contains("气锤") || n.contains("SHOTGUN");
            handPose.update(w.type, weaponFamily(w), shotgun, aimBlend, sprintBlend,
                    moveAmount, walkTime, idleTime, weaponKick, switchAnim,
                    reloadProgress, knifeSwing, lookSwayX, lookSwayY);
            System.arraycopy(handPose.weapon, 0, parent, 0, 16);

            // New rig shares the exact weapon transform; original meshes remain as fallback.
            if (gloveModel == null) {
                if (w.type == MainActivity.KNIFE) drawKnifeForearm(parent);
                else {
                    boxLocal(parent, 0.20f, -0.18f, 0.18f,
                            0.22f, 0.22f, 0.48f, 0xFF505B4D);
                    boxLocal(parent, -0.20f, -0.16f, -0.31f,
                            0.18f, 0.19f, 0.44f, 0xFF505B4D);
                }
            }
            if (w.type == MainActivity.KNIFE) drawKnifeModel(parent, base, accent);

            if (w.type == MainActivity.KNIFE) {
                // 刀具在上方已经绘制；手掌最后绘制，形成握住刀柄的层次。
            } else if (w.type == MainActivity.PISTOL) {
                if (p01Model != null) {
                    drawObjWeapon(p01Model, parent, reloadProgress);
                } else {
                    drawPistolModel(parent, base, dark, accent, reloadProgress);
                }
            } else if (w.type == MainActivity.SNIPER) {
                drawSniperModel(parent, base, dark, accent, reloadProgress);
            } else if (n.contains("气锤") || n.contains("SHOTGUN")) {
                drawShotgunModel(parent, base, dark, accent, reloadProgress);
            } else {
                drawRifleModel(parent, w, base, dark, accent, reloadProgress);
            }

            if (gloveModel != null) {
                drawGloveRig();
            } else {
                handRenderStatus = "HANDS FALLBACK";
                if (w.type == MainActivity.KNIFE) drawKnifeHand(parent);
                else drawWeaponHands(parent, w, reloadProgress, reloadSwing);
            }
            if (muzzleFlash > 0f && w.type != MainActivity.KNIFE) {
                drawMuzzleFlash(parent, muzzleFlash, w);
            }
        }


        /** Render both articulated game-character hands and their connected sleeves. */
        void drawGloveRig() {
            boolean advanced = objRenderer != null;
            handRenderStatus = advanced ? "HANDS+TEX" : "HANDS MESH";
            if (advanced) objRenderer.begin(0f, 0f, 0f);
            try {
                for (WeaponObjModel.Part part : gloveModel.parts) {
                    if ("Right".equals(part.objectName)) drawGlovePart(part, handPose.rightHand, advanced);
                    else if ("Support".equals(part.objectName) && handPose.showLeft)
                        drawGlovePart(part, handPose.leftHand, advanced);
                    else if ("Sleeve".equals(part.objectName)) {
                        drawGlovePart(part, handPose.rightSleeve, advanced);
                        if (handPose.showLeft) drawGlovePart(part, handPose.leftSleeve, advanced);
                    }
                }
            } finally {
                if (advanced) objRenderer.end(program);
            }
        }

        void drawGlovePart(WeaponObjModel.Part part, float[] transform, boolean advanced) {
            if (advanced) objRenderer.draw(part, transform, vp, part.color);
            else drawMesh(part.vertices, part.vertexCount, transform, 0f, 0f, 0f,
                    1f, 1f, 1f, part.color);
        }

        /** Draws the OBJ mesh in the same local coordinate system as the V5.0 viewmodel. */
        void drawObjWeapon(WeaponObjModel.Model weaponModel, float[] p,
                           float reloadProgress) {
            if (weaponModel == null) return;
            float reloadMag = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));
            float slideBack = weaponKick * 0.055f
                    + smooth(0.70f, 0.90f, reloadProgress) * 0.045f;

            // Copy the parent transform so the animated mesh never changes the hand transform.
            System.arraycopy(p, 0, assetParent, 0, 16);
            for (WeaponObjModel.Part part : weaponModel.parts) {
                float x = 0f, y = 0f, z = 0f;
                String object = part.objectName == null ? "" : part.objectName;
                if ("Slide".equalsIgnoreCase(object)
                        || "SlideDetails".equalsIgnoreCase(object)
                        || "Sights".equalsIgnoreCase(object)) {
                    z = slideBack;
                } else if ("Magazine".equalsIgnoreCase(object)) {
                    y = -reloadMag * 0.24f;
                }
                drawMesh(part.vertices, part.vertexCount, assetParent,
                        x, y, z, 1f, 1f, 1f, part.color);
            }
        }

        /** 刀具专用右前臂：不绘制枪械式左手托护木。 */
        void drawKnifeForearm(float[] p) {
            int sleeve = 0xFF4B5948;
            int cuff = 0xFF303A35;
            boxLocalRot(p, 0.24f, -0.36f, 0.48f,
                    0.22f, 0.19f, 0.54f, sleeve, -5f, -5f, -10f);
            boxLocalRot(p, 0.13f, -0.22f, 0.25f,
                    0.21f, 0.17f, 0.20f, cuff, -4f, -4f, -8f);
        }

        /** 刀具专用握持手：掌心包住刀柄，三指与拇指形成握持轮廓。 */
        void drawKnifeHand(float[] p) {
            int glove = 0xFF303A35;
            int seam = 0xFF59645A;
            boxLocalRot(p, 0.025f, -0.085f, 0.145f,
                    0.205f, 0.17f, 0.235f, glove, 0f, 0f, -8f);
            boxLocalRot(p, 0.125f, -0.025f, 0.115f,
                    0.075f, 0.075f, 0.16f, seam, 0f, 0f, -18f);
            for (int i = 0; i < 3; i++) {
                boxLocalRot(p, -0.035f + i * 0.052f, -0.16f, 0.12f,
                        0.045f, 0.055f, 0.17f, glove, 0f, 0f, -5f);
            }
            boxLocalRot(p, -0.075f, -0.045f, 0.20f,
                    0.07f, 0.065f, 0.16f, seam, 0f, 0f, 24f);
            boxLocal(p, 0.02f, -0.19f, 0.22f,
                    0.14f, 0.025f, 0.035f, 0xFF222A27);
        }

        void drawWeaponHands(float[] p, MainActivity.Weapon w,
                             float reloadProgress, float reloadSwing) {
            int glove = 0xFF303A35;
            int seam = 0xFF59645A;
            float leftMove = smooth(0.10f, 0.38f, reloadProgress)
                    * (1f - smooth(0.60f, 0.82f, reloadProgress));

            // 右手握把：手掌、拇指与指节。
            boxLocal(p, 0.17f, -0.29f, 0.17f,
                    0.20f, 0.16f, 0.22f, glove);
            boxLocal(p, 0.27f, -0.25f, 0.08f,
                    0.075f, 0.08f, 0.19f, seam);
            for (int i = 0; i < 3; i++) {
                boxLocal(p, 0.12f + i * 0.045f, -0.36f, 0.10f,
                        0.035f, 0.065f, 0.15f, glove);
            }

            // 左手托住护木；换弹阶段向弹匣区域移动。
            boxLocal(p, -0.16f - leftMove * 0.10f,
                    -0.17f - leftMove * 0.12f,
                    -0.55f + leftMove * 0.22f,
                    0.19f, 0.14f, 0.25f, glove);
            boxLocal(p, -0.16f - leftMove * 0.10f,
                    -0.11f - leftMove * 0.12f,
                    -0.48f + leftMove * 0.22f,
                    0.12f, 0.035f, 0.22f, seam);
            if (reloadProgress > 0.12f && reloadProgress < 0.78f
                    && w.type != MainActivity.SNIPER) {
                boxLocal(p, -0.20f, -0.43f, -0.18f,
                        0.13f, 0.10f, 0.17f, glove);
            }
        }

        void drawMuzzleFlash(float[] p, float strength, MainActivity.Weapon w) {
            float s = 0.75f + strength * 4.2f;
            String n = w.name == null ? "" : w.name.toUpperCase(Locale.ROOT);
            float muzzleZ = -1.72f;
            if (w.type == MainActivity.SNIPER) muzzleZ = -2.08f;
            else if (w.type == MainActivity.PISTOL) muzzleZ = -1.02f;
            else if (n.contains("气锤") || n.contains("SHOTGUN")) muzzleZ = -1.47f;
            else if (w.type == MainActivity.RIFLE && weaponFamily(w) == 0) muzzleZ = -1.82f;
            else if (w.type == MainActivity.RIFLE && weaponFamily(w) == 4) muzzleZ = -2.02f;
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE);
            coneZ(p, 0f, 0f, muzzleZ, 0.105f * s,
                    0.27f * s, 0xDFFF9B35, 0.85f);
            coneZ(p, 0f, 0f, muzzleZ - 0.02f, 0.055f * s,
                    0.20f * s, 0xFFFFE9A6, 1.15f);
            boxLocalGlow(p, 0f, 0f, muzzleZ - 0.08f,
                    0.055f * s, 0.055f * s, 0.20f * s,
                    0xCCFFF3C2, 1.0f);
            GLES20.glDisable(GLES20.GL_BLEND);
        }

        void drawShells() {
            Matrix.setIdentityM(parent, 0);
            for (Shell sh : shells) {
                float fade = clamp(sh.life / 0.72f, 0f, 1f);
                int shellColor = fade > 0.35f ? 0xFFC5A45E : 0xFF92784A;
                boxLocalRot(parent, sh.x, sh.y, sh.z,
                        0.025f, 0.025f, 0.085f, shellColor,
                        sh.spin * 0.7f, sh.spin, sh.spin * 0.3f);
                boxLocal(parent, sh.x, sh.y, sh.z - 0.045f,
                        0.027f, 0.027f, 0.018f, 0xFFE0C27C);
            }
        }

        void drawRifleModel(float[] p, MainActivity.Weapon w,
                            int base, int dark, int accent, float reloadProgress) {
            int family = weaponFamily(w);
            if (family == 1) drawAKModel(p, base, dark, accent, reloadProgress);
            else if (family == 2) drawG36Model(p, base, dark, accent, reloadProgress);
            else if (family == 3) drawBullpupModel(p, base, dark, accent, reloadProgress);
            else if (family == 4) drawRPKModel(p, base, dark, accent, reloadProgress);
            else if (m4a1Model != null) {
                rifleRenderStatus = m4a1RenderLabel;
                drawM4A1ObjModel(p, w, m4a1Model, base, accent, reloadProgress);
            } else {
                rifleRenderStatus = "M4 FALLBACK";
                drawM4Model(p, base, dark, accent, reloadProgress);
            }
        }

        /** V5.3：真实多部件 M4A1 OBJ。模型本体沿 X 轴，旋转后枪口朝屏幕深处 -Z。 */
        void drawM4A1ObjModel(float[] p, MainActivity.Weapon w,
                              WeaponObjModel.Model weaponModel,
                              int base, int accent, float reloadProgress) {
            if (weaponModel == null) return;
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));
            float boltBack = weaponKick * 0.045f
                    + smooth(0.72f, 0.90f, reloadProgress) * 0.075f;

            System.arraycopy(p, 0, assetParent, 0, 16);
            Matrix.translateM(assetParent, 0, 0f, 0f, -0.42f);
            Matrix.rotateM(assetParent, 0, -90f, 0f, 1f, 0f);
            Matrix.scaleM(assetParent, 0, 0.65f, 0.65f, 0.65f);

            boolean advanced = objRenderer != null;
            if (advanced) objRenderer.begin(0f, 0f, 0f);
            try {
                for (WeaponObjModel.Part part : weaponModel.parts) {
                    String object = part.objectName == null ? "" : part.objectName;
                    // Viewmodel-only occlusion fix: shoulder stock sits outside the camera;
                    // preserve the complete 64-part model in the inventory preview.
                    if (object.startsWith("Stock") || "BufferTube".equals(object)
                            || "CastleNut".equals(object) || "SlingMount".equals(object)) continue;
                    float x = 0f, y = 0f, z = 0f;
                    if ("Magazine".equalsIgnoreCase(object)
                            || "MagazineRibs".equalsIgnoreCase(object)
                            || "MagBasePlate".equalsIgnoreCase(object)
                            || "MagFollower".equalsIgnoreCase(object)) {
                        y = -magDrop * 0.30f;
                    }
                    if ("BoltCarrier".equalsIgnoreCase(object)
                            || "BoltCarrierDetail".equalsIgnoreCase(object)
                            || "ChargingHandle".equalsIgnoreCase(object)) x = boltBack;

                    int color = part.color;
                    String material = part.materialName == null ? "" : part.materialName.toLowerCase(Locale.ROOT);
                    if (material.contains("polymer") || material.contains("rubber")) {
                        float tint = (w.name != null && (w.name.contains("黄金")
                                || w.name.contains("烈焰") || w.name.contains("冰"))) ? 0.34f : 0.12f;
                        color = blendColor(color, base, tint);
                    } else if (material.contains("accent")) {
                        color = accent;
                    }
                    if (advanced) {
                        Matrix.setIdentityM(local, 0);
                        Matrix.translateM(local, 0, x, y, z);
                        Matrix.multiplyMM(model, 0, assetParent, 0, local, 0);
                        objRenderer.draw(part, model, vp, color);
                    } else {
                        drawMesh(part.vertices, part.vertexCount, assetParent,
                                x, y, z, 1f, 1f, 1f, color);
                    }
                }
            } finally {
                if (advanced) objRenderer.end(program);
            }
        }

        void drawM4Model(float[] p, int base, int dark, int accent, float reloadProgress) {
            int polymer = blendColor(base, dark, 0.20f);
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));

            // 可伸缩枪托与缓冲管
            boxLocal(p, 0f, 0f, 0.34f, 0.19f, 0.18f, 0.48f, polymer);
            boxLocal(p, 0f, 0f, 0.59f, 0.22f, 0.23f, 0.075f, dark);
            cylinderZ(p, 0f, 0f, 0.06f, 0.052f, 0.34f, 0xFF343B43);
            boxLocal(p, 0f, 0.105f, 0.36f, 0.16f, 0.035f, 0.34f, 0xFF222A32);

            // 上下机匣、抛壳窗与拉机柄装饰
            boxLocal(p, 0f, 0.015f, -0.15f, 0.24f, 0.22f, 0.48f, base);
            boxLocal(p, 0f, 0.125f, -0.15f, 0.22f, 0.045f, 0.43f,
                    blendColor(base, 0xFFD5DCE4, 0.16f));
            boxLocal(p, 0.128f, 0.025f, -0.12f, 0.018f, 0.09f, 0.17f, dark);
            boxLocal(p, 0.145f, 0.025f, -0.12f, 0.012f, 0.045f, 0.11f, 0xFF737D87);
            boxLocal(p, -0.11f, 0.16f, 0.02f, 0.09f, 0.035f, 0.12f, dark);

            // M-LOK 护木、四面导轨与枪管
            boxLocal(p, 0f, 0f, -0.57f, 0.23f, 0.20f, 0.48f, polymer);
            boxLocal(p, 0f, 0.14f, -0.55f, 0.27f, 0.045f, 0.54f, dark);
            boxLocal(p, 0f, -0.13f, -0.55f, 0.25f, 0.035f, 0.48f, dark);
            boxLocal(p, 0.125f, 0f, -0.55f, 0.035f, 0.17f, 0.48f, dark);
            boxLocal(p, -0.125f, 0f, -0.55f, 0.035f, 0.17f, 0.48f, dark);
            for (int i = 0; i < 7; i++) {
                float z = -0.34f - i * 0.065f;
                boxLocal(p, 0.145f, 0.015f, z, 0.012f, 0.055f, 0.022f, 0xFF8B949E);
                boxLocal(p, -0.145f, 0.015f, z, 0.012f, 0.055f, 0.022f, 0xFF8B949E);
            }
            cylinderZ(p, 0f, 0f, -0.78f, 0.036f, 0.91f, 0xFF242B33);
            cylinderZ(p, 0f, 0f, -1.66f, 0.052f, 0.13f, 0xFF12171D);
            cylinderZ(p, 0f, 0f, -1.63f, 0.058f, 0.035f, accent);
            boxLocal(p, 0f, 0.19f, -1.16f, 0.055f, 0.12f, 0.07f, dark);
            boxLocal(p, 0f, 0.19f, -0.20f, 0.055f, 0.11f, 0.07f, dark);

            // 30发弹匣、底板、握把与扳机护圈
            boxLocal(p, 0f, -0.245f - magDrop * 0.30f, -0.16f,
                    0.16f, 0.36f, 0.22f, dark);
            boxLocal(p, 0f, -0.425f - magDrop * 0.30f, -0.16f,
                    0.17f, 0.035f, 0.23f, 0xFF303840);
            for (int i = 0; i < 4; i++) {
                boxLocal(p, 0.084f, -0.20f - i * 0.045f, -0.16f,
                        0.012f, 0.018f, 0.17f, 0xFF525C66);
            }
            boxLocalRot(p, 0.075f, -0.245f, 0.10f,
                    0.15f, 0.34f, 0.17f, 0xFF252C34, -10f, 0f, 0f);
            boxLocal(p, 0f, -0.13f, 0.015f, 0.17f, 0.035f, 0.13f, dark);
            boxLocal(p, 0f, -0.20f, 0.02f, 0.035f, 0.10f, 0.035f, 0xFFB6BFC8);
            boxLocal(p, 0f, -0.18f, -0.06f, 0.18f, 0.025f, 0.025f, dark);

            // 顶部红点瞄具
            boxLocal(p, 0f, 0.20f, -0.30f, 0.19f, 0.045f, 0.24f, dark);
            boxLocal(p, 0f, 0.28f, -0.30f, 0.13f, 0.11f, 0.15f, 0xFF252E38);
            boxLocalGlow(p, 0f, 0.29f, -0.30f, 0.045f, 0.018f, 0.018f,
                    0xFF64D7FF, 0.28f);
        }

        void drawAKModel(float[] p, int base, int dark, int accent, float reloadProgress) {
            int wood = (base == 0xFFFFC928 || base == 0xFF83CFF5)
                    ? blendColor(base, 0xFF795437, 0.55f) : 0xFF795437;
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));

            // 木质枪托与护木
            boxLocalRot(p, 0f, 0f, 0.36f, 0.20f, 0.18f, 0.58f, wood, 0f, 0f, -3f);
            boxLocal(p, 0f, 0f, 0.64f, 0.22f, 0.22f, 0.07f, dark);
            boxLocal(p, 0f, 0f, -0.53f, 0.23f, 0.22f, 0.46f, wood);
            boxLocal(p, 0f, 0.13f, -0.53f, 0.25f, 0.035f, 0.45f, 0xFF4B3527);

            // 机匣与机匣盖
            boxLocal(p, 0f, 0.01f, -0.12f, 0.24f, 0.22f, 0.55f, base);
            boxLocal(p, 0f, 0.14f, -0.12f, 0.22f, 0.045f, 0.53f, blendColor(base, 0xFFD6D9DC, 0.13f));
            boxLocal(p, 0.13f, 0.02f, -0.10f, 0.018f, 0.08f, 0.20f, dark);
            cylinderZ(p, -0.13f, 0.13f, -0.02f, 0.035f, 0.16f, 0xFF303740);

            // 枪管、导气管、准星和环形枪口
            cylinderZ(p, 0f, 0.025f, -0.72f, 0.035f, 1.02f, 0xFF242A31);
            cylinderZ(p, 0f, 0.12f, -0.66f, 0.025f, 0.62f, 0xFF353C43);
            cylinderZ(p, 0f, 0.025f, -1.70f, 0.055f, 0.14f, dark);
            boxLocal(p, 0f, 0.17f, -1.22f, 0.055f, 0.14f, 0.06f, dark);
            boxLocal(p, 0f, 0.18f, -0.16f, 0.05f, 0.10f, 0.07f, dark);

            // 弧形弹匣分段，形成 AK 轮廓
            boxLocalRot(p, 0f, -0.22f - magDrop * 0.25f, -0.18f,
                    0.16f, 0.23f, 0.22f, dark, -5f, 0f, 0f);
            boxLocalRot(p, 0f, -0.39f - magDrop * 0.25f, -0.24f,
                    0.15f, 0.19f, 0.22f, dark, -13f, 0f, 0f);
            boxLocalRot(p, 0f, -0.53f - magDrop * 0.25f, -0.34f,
                    0.14f, 0.13f, 0.20f, dark, -21f, 0f, 0f);
            boxLocal(p, 0f, -0.60f - magDrop * 0.25f, -0.39f,
                    0.15f, 0.035f, 0.20f, 0xFF303840);

            // 握把、扳机护圈与木质握持区域
            boxLocalRot(p, 0.07f, -0.25f, 0.10f,
                    0.15f, 0.34f, 0.18f, 0xFF292E34, -11f, 0f, 0f);
            boxLocal(p, 0f, -0.13f, -0.02f, 0.17f, 0.035f, 0.13f, dark);
            boxLocal(p, 0f, -0.18f, -0.04f, 0.03f, 0.10f, 0.03f, 0xFFB6BFC8);
            boxLocal(p, 0f, 0.20f, -0.14f, 0.17f, 0.035f, 0.50f, dark);
            for (int i = 0; i < 5; i++) {
                boxLocal(p, 0.12f, 0.02f, -0.38f - i * 0.065f,
                        0.012f, 0.075f, 0.018f, 0xFF3A3028);
            }
            boxLocal(p, 0.15f, 0.03f, -0.10f, 0.025f, 0.08f, 0.12f, accent);
        }

        void drawG36Model(float[] p, int base, int dark, int accent, float reloadProgress) {
            int polymer = blendColor(base, dark, 0.16f);
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));
            boxLocal(p, 0f, 0f, 0.34f, 0.20f, 0.20f, 0.56f, polymer);
            boxLocal(p, 0f, 0f, 0.62f, 0.22f, 0.22f, 0.07f, dark);
            boxLocal(p, 0f, 0.02f, -0.12f, 0.25f, 0.23f, 0.52f, base);
            boxLocal(p, 0f, 0.01f, -0.57f, 0.22f, 0.20f, 0.48f, polymer);
            cylinderZ(p, 0f, 0f, -0.78f, 0.035f, 0.91f, dark);
            cylinderZ(p, 0f, 0f, -1.66f, 0.052f, 0.13f, 0xFF111820);
            boxLocal(p, 0f, 0.23f, -0.20f, 0.20f, 0.08f, 0.68f, dark);
            boxLocal(p, 0f, 0.34f, -0.20f, 0.11f, 0.14f, 0.42f, 0xFF303944);
            boxLocal(p, 0f, 0.39f, -0.20f, 0.06f, 0.025f, 0.31f, accent);
            boxLocal(p, 0f, 0.25f, -0.20f, 0.06f, 0.07f, 0.08f, 0xFF5ACAF2);
            boxLocal(p, 0f, -0.24f - magDrop * 0.3f, -0.18f,
                    0.16f, 0.40f, 0.22f, 0xFF303A43);
            for (int i = 0; i < 4; i++) {
                boxLocal(p, 0.085f, -0.12f - i * 0.07f - magDrop * 0.3f,
                        -0.18f, 0.012f, 0.035f, 0.17f, 0xFF7895A5);
            }
            boxLocalRot(p, 0.07f, -0.24f, 0.10f,
                    0.15f, 0.34f, 0.17f, dark, -10f, 0f, 0f);
            boxLocal(p, 0f, -0.14f, -0.04f, 0.17f, 0.035f, 0.13f, dark);
            boxLocal(p, 0f, 0.16f, -0.55f, 0.25f, 0.035f, 0.50f, dark);
        }

        void drawBullpupModel(float[] p, int base, int dark, int accent, float reloadProgress) {
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));
            int polymer = blendColor(base, dark, 0.22f);
            // QBZ式紧凑无托布局：机匣与弹匣靠后，枪管较长。
            boxLocal(p, 0f, 0f, 0.34f, 0.25f, 0.25f, 0.78f, polymer);
            boxLocal(p, 0f, 0.02f, -0.16f, 0.24f, 0.22f, 0.50f, base);
            boxLocal(p, 0f, 0.16f, -0.12f, 0.22f, 0.045f, 0.62f, dark);
            boxLocal(p, 0f, -0.22f - magDrop * 0.3f, 0.30f,
                    0.16f, 0.40f, 0.22f, dark);
            boxLocal(p, 0f, -0.42f - magDrop * 0.3f, 0.30f,
                    0.17f, 0.035f, 0.23f, 0xFF303840);
            boxLocalRot(p, 0.08f, -0.25f, -0.03f,
                    0.15f, 0.34f, 0.17f, dark, -10f, 0f, 0f);
            boxLocal(p, 0f, -0.13f, 0.12f, 0.17f, 0.035f, 0.13f, dark);
            boxLocal(p, 0f, 0.01f, -0.57f, 0.22f, 0.19f, 0.48f, polymer);
            cylinderZ(p, 0f, 0f, -0.79f, 0.034f, 0.92f, dark);
            cylinderZ(p, 0f, 0f, -1.68f, 0.052f, 0.13f, 0xFF111820);
            boxLocal(p, 0f, 0.24f, -0.18f, 0.22f, 0.08f, 0.74f, dark);
            boxLocal(p, 0f, 0.34f, -0.18f, 0.10f, 0.13f, 0.42f, polymer);
            boxLocalGlow(p, 0f, 0.35f, -0.18f, 0.035f, 0.02f, 0.20f,
                    0xFF62D7FF, 0.20f);
            boxLocal(p, 0.13f, 0.02f, -0.28f, 0.025f, 0.10f, 0.25f, accent);
        }

        void drawRPKModel(float[] p, int base, int dark, int accent, float reloadProgress) {
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));
            int wood = base == 0xFFFFC928 ? 0xFF8A673E : 0xFF725039;
            boxLocal(p, 0f, 0f, 0.35f, 0.22f, 0.20f, 0.58f, wood);
            boxLocal(p, 0f, 0f, -0.12f, 0.25f, 0.22f, 0.56f, base);
            boxLocal(p, 0f, 0f, -0.60f, 0.24f, 0.22f, 0.48f, wood);
            cylinderZ(p, 0f, 0.02f, -0.78f, 0.043f, 1.18f, dark);
            cylinderZ(p, 0f, 0.02f, -1.92f, 0.06f, 0.16f, dark);
            boxLocal(p, 0f, 0.20f, -1.42f, 0.06f, 0.14f, 0.07f, dark);
            boxLocal(p, 0f, 0.20f, -0.18f, 0.06f, 0.12f, 0.07f, dark);
            // 大容量弹匣
            boxLocalRot(p, 0f, -0.26f - magDrop * 0.3f, -0.18f,
                    0.18f, 0.44f, 0.25f, dark, -12f, 0f, 0f);
            boxLocal(p, 0f, -0.49f - magDrop * 0.3f, -0.24f,
                    0.19f, 0.035f, 0.25f, 0xFF303840);
            boxLocalRot(p, 0.08f, -0.24f, 0.10f,
                    0.15f, 0.34f, 0.17f, dark, -10f, 0f, 0f);
            // 折叠两脚架
            boxLocalRot(p, -0.11f, -0.23f, -1.02f,
                    0.035f, 0.52f, 0.035f, dark, 0f, 0f, -8f);
            boxLocalRot(p, 0.11f, -0.23f, -1.02f,
                    0.035f, 0.52f, 0.035f, dark, 0f, 0f, 8f);
            boxLocal(p, 0f, 0.15f, -0.58f, 0.24f, 0.035f, 0.70f, dark);
            for (int i = 0; i < 7; i++) {
                boxLocal(p, 0.13f, 0.02f, -0.42f - i * 0.065f,
                        0.015f, 0.06f, 0.02f, accent);
            }
        }

        void drawSniperModel(float[] p, int base, int dark, int accent, float reloadProgress) {
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));
            float bolt = smooth(0.68f, 0.88f, reloadProgress)
                    * (1f - smooth(0.90f, 0.99f, reloadProgress));

            // AWP式枪托、托腮板与机匣
            boxLocal(p, 0f, 0f, 0.38f, 0.24f, 0.22f, 0.70f, base);
            boxLocal(p, 0f, 0.14f, 0.39f, 0.20f, 0.055f, 0.36f, dark);
            boxLocal(p, 0f, 0f, -0.17f, 0.27f, 0.24f, 0.52f, base);
            boxLocal(p, 0f, -0.20f, -0.18f, 0.18f, 0.38f, 0.24f, dark);
            boxLocal(p, 0f, -0.40f, -0.18f, 0.20f, 0.045f, 0.26f, 0xFF303943);

            // 长枪管、枪口制退器与浮置护木
            boxLocal(p, 0f, 0.04f, -0.55f, 0.23f, 0.16f, 0.40f, blendColor(base, dark, 0.24f));
            cylinderZ(p, 0f, 0.02f, -0.76f, 0.042f, 1.23f, dark);
            cylinderZ(p, 0f, 0.02f, -1.94f, 0.065f, 0.16f, 0xFF10151D);
            cylinderZ(p, 0f, 0.02f, -1.90f, 0.071f, 0.035f, accent);

            // 高倍瞄准镜：镜筒、前后镜环、镜片与支架
            boxLocal(p, 0f, 0.20f, -0.18f, 0.22f, 0.075f, 0.55f, dark);
            cylinderZ(p, 0f, 0.31f, -0.12f, 0.095f, 0.72f, 0xFF252D38);
            cylinderZ(p, 0f, 0.31f, -0.10f, 0.125f, 0.075f, 0xFF4C5968);
            cylinderZ(p, 0f, 0.31f, -0.78f, 0.125f, 0.075f, 0xFF4C5968);
            cylinderZ(p, 0f, 0.31f, -0.80f, 0.105f, 0.025f, 0xFF69B9D9);
            cylinderZ(p, 0f, 0.31f, -0.08f, 0.105f, 0.025f, 0xFF385D79);
            boxLocal(p, 0f, 0.43f, -0.42f, 0.11f, 0.055f, 0.12f, dark);
            boxLocal(p, 0f, 0.43f, -0.42f, 0.04f, 0.12f, 0.045f, 0xFF596573);

            // 枪机拉柄随换弹阶段后拉
            boxLocal(p, 0.16f + bolt * 0.09f, 0.04f, -0.05f,
                    0.12f, 0.045f, 0.07f, dark);
            boxLocal(p, 0.22f + bolt * 0.09f, 0.04f, -0.05f,
                    0.05f, 0.13f, 0.05f, 0xFFB4BDC6);

            // 可拆卸弹匣、扳机护圈、握把
            boxLocal(p, 0f, -0.25f - magDrop * 0.30f, -0.18f,
                    0.16f, 0.34f, 0.22f, dark);
            boxLocal(p, 0f, -0.42f - magDrop * 0.30f, -0.18f,
                    0.17f, 0.035f, 0.23f, 0xFF303840);
            boxLocalRot(p, 0.08f, -0.24f, 0.10f,
                    0.15f, 0.34f, 0.17f, dark, -10f, 0f, 0f);

            // 两脚架与枪托底板
            boxLocalRot(p, -0.11f, -0.33f, -0.94f,
                    0.035f, 0.42f, 0.035f, dark, 0f, 0f, -8f);
            boxLocalRot(p, 0.11f, -0.33f, -0.94f,
                    0.035f, 0.42f, 0.035f, dark, 0f, 0f, 8f);
            boxLocal(p, 0f, -0.02f, 0.74f, 0.24f, 0.23f, 0.06f, 0xFF222831);
        }

        void drawPistolModel(float[] p, int base, int dark, int accent, float reloadProgress) {
            float magDrop = smooth(0.12f, 0.34f, reloadProgress)
                    * (1f - smooth(0.48f, 0.68f, reloadProgress));
            float slideBack = smooth(0.70f, 0.90f, reloadProgress) * 0.10f;
            // 套筒座与独立滑套；滑套在射击/换弹阶段产生短行程位移。
            boxLocal(p, 0f, -0.005f, -0.10f, 0.20f, 0.105f, 0.48f, 0xFF343B43);
            boxLocal(p, 0f, 0.105f, -0.10f + slideBack, 0.22f, 0.12f, 0.52f, base);
            boxLocal(p, 0f, 0.17f, -0.10f + slideBack, 0.20f, 0.025f, 0.46f,
                    blendColor(base, 0xFFD9E0E7, 0.18f));
            boxLocal(p, 0.115f, 0.08f, -0.08f + slideBack, 0.015f, 0.07f, 0.15f, dark);
            for (int i = 0; i < 5; i++) {
                boxLocal(p, 0.12f, 0.02f, 0.02f + i * 0.035f,
                        0.012f, 0.10f, 0.012f, 0xFF929BA4);
            }
            cylinderZ(p, 0f, 0.035f, -0.30f, 0.036f, 0.50f, dark);
            cylinderZ(p, 0f, 0.035f, -0.77f, 0.052f, 0.085f, 0xFF10151D);
            boxLocal(p, 0f, 0.19f, -0.30f, 0.045f, 0.075f, 0.05f, dark);
            boxLocal(p, 0f, 0.19f, 0.02f, 0.045f, 0.075f, 0.05f, dark);
            // 握把纹理与弹匣
            boxLocalRot(p, 0.02f, -0.22f, 0.10f,
                    0.18f, 0.43f, 0.23f, dark, -12f, 0f, 0f);
            boxLocal(p, 0.02f, -0.44f - magDrop * 0.30f, 0.10f,
                    0.16f, 0.035f, 0.20f, 0xFF3A424A);
            for (int i = 0; i < 4; i++) {
                boxLocal(p, 0.115f, -0.22f - i * 0.045f, 0.10f,
                        0.012f, 0.018f, 0.16f, 0xFF737D87);
            }
            boxLocal(p, 0f, -0.09f, -0.06f, 0.18f, 0.035f, 0.16f, dark);
            boxLocal(p, 0f, -0.17f, -0.07f, 0.025f, 0.10f, 0.025f, 0xFFB8C0C8);
            // 滑套后坐小幅后移
            boxLocal(p, 0f, 0.105f, -0.10f + slideBack,
                    0.225f, 0.12f, 0.50f, blendColor(base, dark, 0.06f));
            boxLocal(p, 0.12f, 0.11f, -0.08f + slideBack,
                    0.014f, 0.075f, 0.14f, dark);
        }

        void drawKnifeModel(float[] p, int base, int accent) {
            int grip = blendColor(base, 0xFF20262D, 0.58f);
            int blade = blendColor(0xFFB9C5CE, base, 0.12f);

            // 圆柱形防滑刀柄与尾帽，避免旧版长方体刀身的枪管观感。
            cylinderZ(p, 0f, 0f, 0.285f, 0.064f, 0.34f, grip);
            cylinderZ(p, 0f, 0f, 0.345f, 0.073f, 0.065f, 0xFF7C8790);
            for (int i = 0; i < 4; i++) {
                cylinderZ(p, 0f, 0f, 0.235f - i * 0.067f,
                        0.068f, 0.018f, (i % 2 == 0) ? accent : 0xFF414A52);
            }

            // 横向护手：将刀柄和刀身清楚分开。
            boxLocalRot(p, 0f, 0f, -0.055f,
                    0.31f, 0.055f, 0.085f, 0xFF252D35, 0f, 0f, -3f);
            boxLocal(p, -0.145f, 0f, -0.055f,
                    0.035f, 0.075f, 0.09f, accent);
            boxLocal(p, 0.145f, 0f, -0.055f,
                    0.035f, 0.075f, 0.09f, accent);

            // 多边形刀刃：宽根部、收窄刀尖、双面金属面和封闭侧边。
            drawMesh(knifeBladeBuffer, knifeBladeVertexCount, p,
                    0f, 0.018f, -0.425f,
                    0.18f, 0.055f, 0.72f, blade);
            // 刀刃高光与中脊，强调锋线，不再使用整条银色方块模拟刀刃。
            boxLocal(p, -0.066f, 0.047f, -0.405f,
                    0.008f, 0.004f, 0.47f, 0xFFE8EEF2);
            boxLocal(p, 0.012f, 0.048f, -0.385f,
                    0.006f, 0.003f, 0.39f,
                    blendColor(blade, 0xFF6F7D87, 0.34f));
            boxLocal(p, 0f, -0.049f, -0.40f,
                    0.11f, 0.004f, 0.42f, 0xFF7F8D98);
        }

        void drawShotgunModel(float[] p, int base, int dark, int accent, float reloadProgress) {
            float pump = (float) Math.sin(reloadProgress * Math.PI) * 0.12f;
            boxLocal(p, 0f, 0f, 0.34f, 0.22f, 0.19f, 0.58f, dark);
            boxLocal(p, 0f, 0f, 0.62f, 0.23f, 0.22f, 0.07f, 0xFF222831);
            boxLocal(p, 0f, 0f, -0.12f, 0.25f, 0.23f, 0.48f, base);
            cylinderZ(p, -0.07f, 0.02f, -0.42f, 0.052f, 1.05f, dark);
            cylinderZ(p, 0.07f, 0.02f, -0.42f, 0.052f, 1.05f, dark);
            cylinderZ(p, -0.07f, 0.02f, -1.43f, 0.068f, 0.13f, 0xFF111820);
            cylinderZ(p, 0.07f, 0.02f, -1.43f, 0.068f, 0.13f, 0xFF111820);
            boxLocal(p, 0f, -0.12f, -0.42f + pump,
                    0.27f, 0.20f, 0.38f, blendColor(base, dark, 0.18f));
            boxLocal(p, 0f, -0.24f, -0.14f, 0.18f, 0.34f, 0.22f, dark);
            boxLocal(p, 0f, 0.18f, -0.16f, 0.18f, 0.05f, 0.52f, dark);
            boxLocal(p, 0f, 0.25f, -0.18f, 0.045f, 0.10f, 0.08f, accent);
        }

        int blendColor(int a, int b, float t) {
            t = clamp(t, 0f, 1f);
            int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
            int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
            int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
            return Color.rgb(r, g, bl);
        }

        /** Closed, tapered five-sided knife blade mesh. Local long axis is Z. */
        FloatBuffer createKnifeBlade() {
            ArrayList<Float> data = new ArrayList<>();
            float[][] top = {
                    {-0.50f,  0.50f,  0.48f},
                    { 0.50f,  0.50f,  0.48f},
                    { 0.43f,  0.50f, -0.16f},
                    { 0.00f,  0.50f, -0.50f},
                    {-0.43f,  0.50f, -0.16f}
            };
            float[][] bottom = {
                    {-0.50f, -0.50f,  0.48f},
                    { 0.50f, -0.50f,  0.48f},
                    { 0.43f, -0.50f, -0.16f},
                    { 0.00f, -0.50f, -0.50f},
                    {-0.43f, -0.50f, -0.16f}
            };

            // Upper and lower flat faces.
            addTriangle(data, top[0], top[1], top[2], 0f, 1f, 0f);
            addTriangle(data, top[0], top[2], top[3], 0f, 1f, 0f);
            addTriangle(data, top[0], top[3], top[4], 0f, 1f, 0f);
            addTriangle(data, bottom[2], bottom[1], bottom[0], 0f, -1f, 0f);
            addTriangle(data, bottom[3], bottom[2], bottom[0], 0f, -1f, 0f);
            addTriangle(data, bottom[4], bottom[3], bottom[0], 0f, -1f, 0f);

            // Five closed side faces.
            addFace(data, top[0], bottom[0], bottom[1], top[1], 0f, 0f, 1f);
            addFace(data, top[1], bottom[1], bottom[2], top[2], 1f, 0f, 0f);
            addFace(data, top[2], bottom[2], bottom[3], top[3], 0.7f, 0f, -0.7f);
            addFace(data, top[3], bottom[3], bottom[4], top[4], -0.7f, 0f, -0.7f);
            addFace(data, top[4], bottom[4], bottom[0], top[0], -1f, 0f, 0f);
            return toBuffer(data);
        }

        void addTriangle(ArrayList<Float> data, float[] a, float[] b,
                         float[] c, float nx, float ny, float nz) {
            float[] normal = {nx, ny, nz};
            addVertex(data, a, normal);
            addVertex(data, b, normal);
            addVertex(data, c, normal);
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

        FloatBuffer createCone(int segments) {
            ArrayList<Float> data = new ArrayList<>();
            float[] tip = {0f, 0f, -1f};
            for (int i = 0; i < segments; i++) {
                double a0 = 2.0 * Math.PI * i / segments;
                double a1 = 2.0 * Math.PI * (i + 1) / segments;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float[] p0 = {c0 * 0.5f, s0 * 0.5f, 0f};
                float[] p1 = {c1 * 0.5f, s1 * 0.5f, 0f};
                float nx = c0 + c1, ny = s0 + s1;
                float inv = 1f / (float) Math.sqrt(nx * nx + ny * ny + 0.55f * 0.55f);
                float[] n = {nx * inv, ny * inv, 0.55f * inv};
                addVertex(data, tip, n);
                addVertex(data, p0, n);
                addVertex(data, p1, n);
                addVertex(data, new float[]{0f, 0f, 0f}, new float[]{0f, 0f, 1f});
                addVertex(data, p1, new float[]{0f, 0f, 1f});
                addVertex(data, p0, new float[]{0f, 0f, 1f});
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
                // Mask behind the controls; the scope never covers the touch UI.
                if (sniperScoped()) drawCrosshair(c);
                drawStatus(c);
                drawMinimap(c);
                drawControls(c);
                if (!sniperScoped()) drawCrosshair(c);
                drawKillFeed(c);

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
            panel(c, 16, 67, 120, 3, 0xFF333C48);
            panel(c, 16, 67, 120 * clamp(playerArmor / 100f, 0f, 1f), 3, 0xFF58CFFF);

            panel(c, w / 2f - 110, 6, 220, 49, 0xCC101827);
            text(c, "BLUE " + blueScore, w / 2f - 98, 25, 17, 0xFF59C9FF);
            text(c, "RED " + redScore, w / 2f + 35, 25, 17, 0xFFFF6464);

            long seconds = (SystemClock.uptimeMillis() - startTime) / 1000L;
            String timer = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
            if (elimination()) timer = "回合 " + round + "  " + blueRounds + ":" + redRounds;
            text(c, timer, w / 2f - 35, 44, 13, Color.WHITE);
            text(c, "击杀 " + kills + "  死亡 " + deaths, 12, 91, 13, Color.WHITE);
            text(c, "QZKING " + VERSION, 12, 107, 9, 0xFFB9C7D1);
            if (sniperScoped()) {
                text(c, "SCOPE CLEAR", 12, 157, 9, 0xFF8DE6AA);
            }
            if (!rifleRenderStatus.isEmpty() && !playerDead) {
                text(c, rifleRenderStatus, 12, 120, 9,
                        rifleRenderStatus.startsWith("OBJ+TEX") ? 0xFF8DE6AA : 0xFFFFCF81);
            }

            if (!handRenderStatus.isEmpty() && !playerDead) {
                text(c, handRenderStatus, 12, rifleRenderStatus.isEmpty() ? 120 : 132, 9,
                        handRenderStatus.equals("HANDS+TEX") ? 0xFF8DE6AA : 0xFFFFCF81);
            }

            if (!characterRenderStatus.isEmpty() && !playerDead) {
                float statusY = 120f + (rifleRenderStatus.isEmpty()?0f:12f)
                        + (handRenderStatus.isEmpty()?0f:12f);
                text(c, characterRenderStatus, 12, statusY, 9,
                        characterRenderStatus.startsWith("AI RIG")?0xFF8DE6AA:0xFFFFCF81);
            }

            panel(c, w / 2f - 105, h - 52, 210, 45, 0xCC101827);
            String ammunition;
            if (currentSlot == 3) ammunition = "∞";
            else if (reloadUntil[currentSlot] != 0L) ammunition = "换弹中";
            else ammunition = ammo[currentSlot] + "/" + reserve[currentSlot];

            text(c, ammunition, w / 2f - 32, h - 33, 18, Color.WHITE);
            text(c, weapons[currentSlot].name, w / 2f - 75, h - 15, 13,
                    MainActivity.COLORS[weapons[currentSlot].grade]);
            if (currentSlot != 3 && reloadUntil[currentSlot] != 0L) {
                float progress = 1f - clamp((reloadUntil[currentSlot] - SystemClock.uptimeMillis())
                        / (float) Math.max(1, weapons[currentSlot].reloadTime), 0f, 1f);
                panel(c, w / 2f - 95, h - 7, 190, 3, 0xFF333A42);
                panel(c, w / 2f - 95, h - 7, 190 * progress, 3, 0xFF56D6FF);
            }
        }

        void drawKillFeed(Canvas c) {
            if (killFeedUntil > SystemClock.uptimeMillis() && !killFeedMessage.isEmpty()) {
                float alpha = clamp((killFeedUntil - SystemClock.uptimeMillis()) / 500f, 0f, 1f);
                int color = Color.argb((int) (230 * alpha), 255, 230, 180);
                panel(c, w / 2f - 96, 61, 192, 25, 0x99101827);
                text(c, killFeedMessage, w / 2f - 86, 78, 10, color);
            }
        }

        void drawMinimap(Canvas c) {
            float size = 104f;
            float x = w - size - 12f;
            float y = 48f;
            float scale = size / MAP_SIZE;

            panel(c, x - 2f, y - 2f, size + 4f, size + 4f, 0xEE0B1420);
            panel(c, x, y, size, size, 0xBB101827);
            p.setColor(0x334E6270);
            p.setStrokeWidth(0.7f);
            for (int i = 1; i < 4; i++) {
                float gx = x + size * i / 4f;
                float gy = y + size * i / 4f;
                c.drawLine(gx, y, gx, y + size, p);
                c.drawLine(x, gy, x + size, gy, p);
            }

            for (Wall wall : walls) {
                p.setColor(wall.kind == 0 ? 0xFF71818D
                        : (wall.kind == 1 ? 0xFF9B7954 : 0xFF8D999E));
                c.drawRect(x + wall.x * scale, y + wall.z * scale,
                        x + (wall.x + wall.w) * scale,
                        y + (wall.z + wall.d) * scale, p);
            }

            for (Bot b : bots) {
                if (b.dead) continue;
                p.setColor(b.enemy ? 0xFFFF5555 : 0xFF4CBFFF);
                c.drawCircle(x + b.x * scale, y + b.z * scale, 2.7f, p);
            }

            float px = x + playerX * scale;
            float py = y + playerZ * scale;
            float rad = (float) Math.toRadians(yaw);
            p.setColor(0xFF52FF91);
            c.drawCircle(px, py, 3.8f, p);
            p.setColor(0xFFB8FFD0);
            p.setStrokeWidth(1.8f);
            c.drawLine(px, py, px + (float) Math.sin(rad) * 9f,
                    py + (float) Math.cos(rad) * 9f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.1f);
            p.setColor(0x8858B9E8);
            c.drawRect(x, y, x + size, y + size, p);
            p.setStyle(Paint.Style.FILL);
            text(c, "N", x + size * 0.5f - 3f, y + 9f, 8, 0xFFCBD7E0);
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
            if (sniperScoped()) {
                float r = Math.min(h, w) * 0.46f;
                Path mask = new Path();
                mask.addRect(0, 0, w, h, Path.Direction.CW);
                mask.addCircle(cx, cy, r, Path.Direction.CCW);
                mask.setFillType(Path.FillType.EVEN_ODD);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF080C11);
                c.drawPath(mask, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.4f);
                p.setColor(0xFF15212B);
                c.drawCircle(cx, cy, r-1.2f, p);
                // Thin, high-contrast reticle with an open center for target visibility.
                p.setColor(0xEE000000);
                p.setStrokeWidth(1.20f);
                c.drawLine(cx-r+2,cy,cx-5,cy,p);
                c.drawLine(cx+5,cy,cx+r-2,cy,p);
                c.drawLine(cx,cy-r+2,cx,cy-5,p);
                c.drawLine(cx,cy+5,cx,cy+r-2,p);
                p.setColor(0xEFFFFFFF);
                p.setStrokeWidth(.65f);
                c.drawLine(cx-25,cy+.8f,cx-5,cy+.8f,p);
                c.drawLine(cx+5,cy+.8f,cx+25,cy+.8f,p);
                c.drawLine(cx+.8f,cy-25,cx+.8f,cy-5,p);
                c.drawLine(cx+.8f,cy+5,cx+.8f,cy+25,p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFF6A60);
                c.drawCircle(cx, cy, .8f, p);
            } else {
                float movement = clamp(Math.abs(moveX) + Math.abs(moveY), 0f, 1f);
                float gap = 4f + movement * 5f + sprintBlend * 6f + recoil * 7f;
                p.setColor(Color.WHITE);
                p.setStrokeWidth(1.8f);
                c.drawLine(cx - gap - 7f, cy, cx - gap, cy, p);
                c.drawLine(cx + gap, cy, cx + gap + 7f, cy, p);
                c.drawLine(cx, cy - gap - 7f, cx, cy - gap, p);
                c.drawLine(cx, cy + gap, cx, cy + gap + 7f, p);
                c.drawCircle(cx, cy, 1.4f, p);
            }

            if (hitMarkerTime > 0f) {
                float alpha = clamp(hitMarkerTime / 0.22f, 0f, 1f);
                p.setColor(Color.argb((int) (255 * alpha),
                        hitMarkerKill ? 255 : 255, hitMarkerKill ? 190 : 255, 255));
                p.setStrokeWidth(2.3f);
                float r = hitMarkerKill ? 12f : 8f;
                c.drawLine(cx - r, cy - r, cx - 3f, cy - 3f, p);
                c.drawLine(cx + r, cy - r, cx + 3f, cy - 3f, p);
                c.drawLine(cx - r, cy + r, cx - 3f, cy + 3f, p);
                c.drawLine(cx + r, cy + r, cx + 3f, cy + 3f, p);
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
                            lookSwayX = clamp(lookSwayX + (px - lastAimX) * .09f, -3.5f, 3.5f);
                            lookSwayY = clamp(lookSwayY + (py - lastAimY) * .075f, -3f, 3f);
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
