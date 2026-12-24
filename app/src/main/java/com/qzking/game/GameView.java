package com.qzking.game;

import android.graphics.*;
import android.view.*;
import android.content.*;
import android.widget.*;
import java.util.*;

public class GameView extends View {

    public boolean active = true;

    private final MainActivity activity;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Random random = new Random();

    private final int mode;

    private float screenW;
    private float screenH;

    private float density;

    private long lastTime;

    private int kills = 0;
    private int blueScore = 0;
    private int redScore = 0;

    private float joystickX = 0;
    private float joystickY = 0;

    private float aimX = 0;
    private float aimY = 0;

    private boolean firing = false;
    private boolean sprinting = false;

    private float fireCooldown = 0;
    private float reloadTime = 0;

    private float cameraX = 0;
    private float cameraY = 0;

    private float cameraShake = 0;

    private int maxAmmo = 30;
    private int ammo = 30;
    private int reserveAmmo = 120;

    private int hp = 100;
    private int armor = 50;

    private float playerSpeed = 210;

    private boolean gameOver = false;

    private long gameStart;

    private int killsTarget = 30;

    private final ArrayList<Enemy> enemies =
            new ArrayList<>();

    private final ArrayList<Bullet> bullets =
            new ArrayList<>();

    private final ArrayList<Obstacle> obstacles =
            new ArrayList<>();

    private final ArrayList<Particle> particles =
            new ArrayList<>();

    private final ArrayList<Pointer> pointers =
            new ArrayList<>();

    private final RectF playerRect = new RectF();

    private float worldWidth = 2600;
    private float worldHeight = 1900;

    private float joystickRadius = 75;

    private boolean reloadButtonPressed = false;

    private int selectedWeapon = 0;

    private long lastSpawn = 0;

    private final float playerRadius = 28;

    private final int BLUE = Color.rgb(45,175,255);
    private final int RED = Color.rgb(255,75,75);
    private final int GREEN = Color.rgb(65,235,130);
    private final int WHITE = Color.WHITE;

    private final int BG = Color.rgb(16,34,27);

    private final int PANEL = Color.rgb(29,43,57);

    // ============================
    // 玩家
    // ============================

    class Player {

        float x;
        float y;

        float angle;

        float hp = 100;

        float armor = 50;

        float speed = 210;

        float animation = 0;

        float recoil = 0;

        Player() {

            x = worldWidth / 2;

            y = worldHeight / 2;

        }

    }

    private final Player player = new Player();

    // ============================
    // AI敌人
    // ============================

    class Enemy {

        float x;
        float y;

        float hp = 100;

        float maxHp = 100;

        float angle;

        float speed;

        float attackTimer;

        float shootTimer;

        float animation;

        float flash;

        float radius = 25;

        int role;

        int state;

        String name;

        boolean alive = true;

        Enemy(
                float x,
                float y,
                int id
        ) {

            this.x = x;
            this.y = y;

            role = random.nextInt(5);

            speed = 55 + random.nextInt(35);

            name = "RED-" +
                    String.format(
                            Locale.US,
                            "%02d",
                            id
                    );

            attackTimer = 1;

            shootTimer = 1;
        }

    }

    // ============================
    // 子弹
    // ============================

    class Bullet {

        float x;
        float y;

        float vx;
        float vy;

        float damage;

        float life = 2;

        boolean enemy;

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

    // ============================
    // 地图障碍物
    // ============================

    class Obstacle {

        RectF rect;

        int color;

        Obstacle(
                float x,
                float y,
                float w,
                float h
        ) {

            rect = new RectF(
                    x,
                    y,
                    x + w,
                    y + h
            );

            color = Color.rgb(
                    65,
                    76,
                    87
            );
        }

    }

    // ============================
    // 粒子效果
    // ============================

    class Particle {

        float x;
        float y;

        float vx;
        float vy;

        float life;

        float size;

        int color;

        Particle(
                float x,
                float y,
                int color
        ) {

            this.x = x;
            this.y = y;

            this.color = color;

            vx = (random.nextFloat() - .5f) * 300;

            vy = (random.nextFloat() - .5f) * 300;

            life = .45f;

            size = 4 + random.nextFloat() * 7;
        }

    }

    class Pointer {

        int id;

        float x;
        float y;

    }

    // ============================
    // 构造函数
    // ============================

    public GameView(
            MainActivity activity,
            int mode
    ) {

        super(activity);

        this.activity = activity;

        this.mode = mode;

        density = getResources()
                .getDisplayMetrics()
                .density;

        setFocusable(true);

        setFocusableInTouchMode(true);

        setLayerType(View.LAYER_TYPE_HARDWARE,null);

        initMap();

        initEnemies();

        gameStart = System.currentTimeMillis();

        lastTime = System.currentTimeMillis();

    }

    // ============================
    // 初始化地图
    // ============================

    private void initMap() {

        obstacles.clear();

        obstacles.add(
                new Obstacle(
                        350,250,230,230
                )
        );

        obstacles.add(
                new Obstacle(
                        850,500,250,220
                )
        );

        obstacles.add(
                new Obstacle(
                        1450,280,240,240
                )
        );

        obstacles.add(
                new Obstacle(
                        1900,850,260,220
                )
        );

        obstacles.add(
                new Obstacle(
                        450,1250,280,230
                )
        );

        obstacles.add(
                new Obstacle(
                        1200,1400,300,180
                )
        );

        obstacles.add(
                new Obstacle(
                        2100,300,180,300
                )
        );

    }

    // ============================
    // 初始化AI
    // ============================

    private void initEnemies() {

        enemies.clear();

        int count = mode == MainActivity.MODE_TRAINING
                ? 6
                : 5;

        for(int i = 0; i < count; i++) {

            spawnEnemy(i + 1);

        }

    }

    private void spawnEnemy(int id) {

        float angle =
                random.nextFloat() *
                (float)Math.PI * 2;

        float distance =
                550 + random.nextInt(500);

        float x =
                player.x +
                (float)Math.sin(angle) *
                distance;

        float y =
                player.y +
                (float)Math.cos(angle) *
                distance;

        x = clamp(x,100,worldWidth-100);

        y = clamp(y,100,worldHeight-100);

        if(collidesObstacle(x,y,30)) {

            x = clamp(
                    x + 350,
                    100,
                    worldWidth - 100
            );

            y = clamp(
                    y + 350,
                    100,
                    worldHeight - 100
            );

        }

        Enemy enemy = new Enemy(x,y,id);

        enemies.add(enemy);

    }

    // ============================
    // 工具函数
    // ============================

    private float clamp(
            float value,
            float min,
            float max
    ) {

        return Math.max(
                min,
                Math.min(max,value)
        );

    }

    private float distance(
            float x1,
            float y1,
            float x2,
            float y2
    ) {

        return (float)Math.hypot(
                x2-x1,
                y2-y1
        );

    }

    private float normalizeAngle(float a) {

        while(a > Math.PI) a -= Math.PI * 2;

        while(a < -Math.PI) a += Math.PI * 2;

        return a;

    }

    private boolean collidesObstacle(
            float x,
            float y,
            float radius
    ) {

        for(Obstacle o : obstacles) {

            RectF r = new RectF(o.rect);

            r.inset(-radius,-radius);

            if(r.contains(x,y)) {

                return true;

            }

        }

        return false;

    }

    // ============================
    // 游戏更新
    // ============================

    private void update(float dt) {

        if(!active || gameOver) return;

        player.animation += dt * 8;

        player.recoil = Math.max(
                0,
                player.recoil - dt * 5
        );

        cameraShake = Math.max(
                0,
                cameraShake - dt * 15
        );

        fireCooldown = Math.max(
                0,
                fireCooldown - dt
        );

        reloadTime = Math.max(
                0,
                reloadTime - dt
        );

        if(reloadTime == 0 &&
                ammo == 0 &&
                reserveAmmo > 0) {

            reload();

        }

        updatePlayer(dt);

        updateEnemies(dt);

        updateBullets(dt);

        updateParticles(dt);

        updateCamera();

        if(firing && fireCooldown <= 0) {

            shoot();

        }

        if(System.currentTimeMillis()-lastSpawn > 6000
                && enemies.size() < 8
                && mode != MainActivity.MODE_TRAINING) {

            spawnEnemy(enemies.size()+1);

            lastSpawn = System.currentTimeMillis();

        }

        if(hp <= 0) {

            finish(false);

        }

        if(mode != MainActivity.MODE_TRAINING
                && blueScore >= killsTarget) {

            finish(true);

        }

    }

    // ============================
    // 玩家移动
    // ============================

    private void updatePlayer(float dt) {

        float speed = sprinting
                ? playerSpeed * 1.65f
                : playerSpeed;

        float forward = -joystickY;

        float side = joystickX;

        float dx =
                (float)Math.sin(player.angle) *
                forward +
                (float)Math.cos(player.angle) *
                side;

        float dy =
                (float)Math.cos(player.angle) *
                forward -
                (float)Math.sin(player.angle) *
                side;

        float length =
                (float)Math.hypot(dx,dy);

        if(length > 1) {

            dx /= length;

            dy /= length;

        }

        float nx = player.x + dx * speed * dt;

        float ny = player.y + dy * speed * dt;

        if(!collidesObstacle(nx,player.y,playerRadius)) {

            player.x = nx;

        }

        if(!collidesObstacle(player.x,ny,playerRadius)) {

            player.y = ny;

        }

        player.x = clamp(
                player.x,
                50,
                worldWidth - 50
        );

        player.y = clamp(
                player.y,
                50,
                worldHeight - 50
        );

    }

    // ============================
    // AI系统
    // ============================

    private void updateEnemies(float dt) {

        for(Enemy e : enemies) {

            if(!e.alive) continue;

            e.animation += dt * 7;

            e.flash = Math.max(
                    0,
                    e.flash - dt
            );

            float dx = player.x - e.x;

            float dy = player.y - e.y;

            float d = (float)Math.hypot(dx,dy);

            e.angle = (float)Math.atan2(dx,dy);

            boolean hasCover = false;

            for(Obstacle o : obstacles) {

                float cx = o.rect.centerX();

                float cy = o.rect.centerY();

                if(distance(e.x,e.y,cx,cy)<160) {

                    hasCover = true;

                    break;

                }

            }

            // AI追击

            if(d > 260) {

                float nx =
                        e.x +
                        (dx/d) *
                        e.speed *
                        dt;

                float ny =
                        e.y +
                        (dy/d) *
                        e.speed *
                        dt;

                if(!collidesObstacle(nx,ny,e.radius)) {

                    e.x = nx;

                    e.y = ny;

                } else {

                    e.angle += 1.2f;

                }

            }

            // AI寻找攻击位置

            else if(d > 170) {

                if(!hasCover) {

                    e.state = 1;

                } else {

                    e.state = 2;

                    e.angle +=
                            (float)Math.sin(
                                    e.animation
                            ) * dt;

                }

            }

            // AI攻击

            if(d < 650) {

                e.shootTimer -= dt;

                if(e.shootTimer <= 0) {

                    e.shootTimer =
                            1.2f +
                            random.nextFloat() * 1.2f;

                    enemyShoot(e);

                }

            }

        }

    }

    // ============================
    // AI射击
    // ============================

    private void enemyShoot(Enemy e) {

        float a = e.angle;

        float error =
                (random.nextFloat()-.5f)*.22f;

        a += error;

        float speed = 620;

        bullets.add(
                new Bullet(
                        e.x,
                        e.y,
                        (float)Math.sin(a)*speed,
                        (float)Math.cos(a)*speed,
                        7,
                        true
                )
        );

    }

    // ============================
    // 玩家射击
    // ============================

    private void shoot() {

        if(ammo <= 0) {

            reload();

            return;

        }

        if(reloadTime > 0) return;

        ammo--;

        fireCooldown = .16f;

        player.recoil = 1;

        cameraShake = 3;

        float a = player.angle;

        float speed = 1200;

        bullets.add(
                new Bullet(
                        player.x,
                        player.y,
                        (float)Math.sin(a)*speed,
                        (float)Math.cos(a)*speed,
                        40,
                        false
                )
        );

        createParticles(
                player.x +
                        (float)Math.sin(a)*50,
                player.y +
                        (float)Math.cos(a)*50,
                0xFFFFD36A,
                4
        );

        invalidate();

    }

    // ============================
    // 换弹
    // ============================

    private void reload() {

        if(reloadTime > 0) return;

        if(ammo >= maxAmmo) return;

        if(reserveAmmo <= 0) return;

        reloadTime = 1.5f;

        postDelayed(() -> {

            if(!active || gameOver) return;

            int need = maxAmmo - ammo;

            int amount = Math.min(
                    need,
                    reserveAmmo
            );

            ammo += amount;

            reserveAmmo -= amount;

            invalidate();

        },1500);

    }

    // ============================
    // 子弹更新
    // ============================

    private void updateBullets(float dt) {

        Iterator<Bullet> it = bullets.iterator();

        while(it.hasNext()) {

            Bullet b = it.next();

            b.x += b.vx * dt;

            b.y += b.vy * dt;

            b.life -= dt;

            if(b.life <= 0) {

                it.remove();

                continue;

            }

            if(b.enemy) {

                if(distance(
                        b.x,b.y,
                        player.x,player.y
                ) < playerRadius + 8) {

                    if(armor > 0) {

                        int absorbed = Math.min(
                                armor,
                                (int)b.damage
                        );

                        armor -= absorbed;

                        hp -= (int)b.damage - absorbed;

                    } else {

                        hp -= (int)b.damage;

                    }

                    hp = Math.max(0,hp);

                    createParticles(
                            player.x,
                            player.y,
                            RED,
                            5
                    );

                    it.remove();

                    continue;

                }

            } else {

                Enemy target = null;

                for(Enemy e : enemies) {

                    if(distance(
                            b.x,b.y,
                            e.x,e.y
                    ) < e.radius + 12) {

                        target = e;

                        break;

                    }

                }

                if(target != null) {

                    target.hp -= b.damage;

                    target.flash = .15f;

                    createParticles(
                            b.x,b.y,
                            0xFFFFAA66,
                            5
                    );

                    if(target.hp <= 0) {

                        enemies.remove(target);

                        kills++;

                        blueScore++;

                        activity.totalKills++;

                        if(mode != MainActivity.MODE_TRAINING) {

                            activity.points += 5;

                        }

                        activity.saveGame();

                        if(mode != MainActivity.MODE_TRAINING) {

                            if(activity.points >= 600) {

                                activity.points = 600;

                            }

                        }

                    }

                    it.remove();

                    continue;

                }

            }

            if(collidesObstacle(
                    b.x,
                    b.y,
                    5
            )) {

                it.remove();

            }

        }

    }

    // ============================
    // 粒子
    // ============================

    private void createParticles(
            float x,
            float y,
            int color,
            int count
    ) {

        for(int i=0;i<count;i++) {

            particles.add(
                    new Particle(x,y,color)
            );

        }

    }

    private void updateParticles(float dt) {

        Iterator<Particle> it =
                particles.iterator();

        while(it.hasNext()) {

            Particle a = it.next();

            a.x += a.vx * dt;

            a.y += a.vy * dt;

            a.life -= dt;

            if(a.life <= 0) {

                it.remove();

            }

        }

    }

    // ============================
    // 摄像机
    // ============================

    private void updateCamera() {

        cameraX = player.x - screenW/2;

        cameraY = player.y - screenH/2;

        cameraX = clamp(
                cameraX,
                0,
                worldWidth-screenW
        );

        cameraY = clamp(
                cameraY,
                0,
                worldHeight-screenH
        );

    }

    // ============================
    // 世界坐标转屏幕坐标
    // ============================

    private float sx(float x) {

        return x-cameraX;

    }

    private float sy(float y) {

        return y-cameraY;

    }

    // ============================
    // 绘图基础
    // ============================

    private void color(int c) {

        p.setColor(c);

        p.setStyle(Paint.Style.FILL);

        p.setStrokeWidth(1);

    }

    private void drawText(
            Canvas c,
            String s,
            float x,
            float y,
            float size,
            int color
    ) {

        p.setColor(color);

        p.setStyle(Paint.Style.FILL);

        p.setTextSize(size);

        p.setTypeface(
                Typeface.create(
                        "sans-serif",
                        Typeface.BOLD
                )
        );

        c.drawText(s,x,y,p);

    }

    private void rect(
            Canvas c,
            float l,
            float t,
            float r,
            float b,
            int color
    ) {

        color(color);

        c.drawRect(l,t,r,b,p);

    }

    private void circle(
            Canvas c,
            float x,
            float y,
            float radius,
            int color
    ) {

        color(color);

        c.drawCircle(x,y,radius,p);

    }

    // ============================
    // 地图
    // ============================

    private void drawMap(Canvas c) {

        c.drawColor(BG);

        // 网格

        p.setColor(0xFF263B32);

        p.setStrokeWidth(1);

        for(int x=0;x<worldWidth;x+=80) {

            float xx=sx(x);

            if(xx<0||xx>screenW) continue;

            c.drawLine(
                    xx,0,
                    xx,screenH,
                    p
            );

        }

        for(int y=0;y<worldHeight;y+=80) {

            float yy=sy(y);

            if(yy<0||yy>screenH) continue;

            c.drawLine(
                    0,yy,
                    screenW,yy,
                    p
            );

        }

        // 障碍物

        for(Obstacle o : obstacles) {

            float l=sx(o.rect.left);

            float t=sy(o.rect.top);

            float r=sx(o.rect.right);

            float b=sy(o.rect.bottom);

            if(r<0||l>screenW||
                    b<0||t>screenH) continue;

            color(o.color);

            c.drawRoundRect(
                    l,t,r,b,
                    12,12,
                    p
            );

            p.setStyle(Paint.Style.STROKE);

            p.setColor(0xFF9BA8B4);

            p.setStrokeWidth(5);

            c.drawRoundRect(
                    l,t,r,b,
                    12,12,
                    p
            );

            p.setStyle(Paint.Style.FILL);

        }

    }

    // ============================
    // 绘制人物
    // ============================

    private void drawCharacter(
            Canvas c,
            float x,
            float y,
            float angle,
            int teamColor,
            boolean isPlayer,
            float animation,
            float hpValue
    ) {

        c.save();

        c.translate(
                sx(x),
                sy(y)
        );

        c.rotate(
                (float)Math.toDegrees(angle)
        );

        float bob =
                (float)Math.sin(animation)*3;

        // 阴影

        circle(
                c,
                0,
                8,
                28,
                0x66000000
        );

        // 双腿

        rect(
                c,
                -19,
                -2+bob,
                -7,
                26+bob,
                0xFF202A35
        );

        rect(
                c,
                7,
                -2-bob,
                19,
                26-bob,
                0xFF202A35
        );

        // 靴子

        color(0xFF101720);

        c.drawRoundRect(
                -21,
                20+bob,
                -4,
                29+bob,
                5,5,
                p
        );

        c.drawRoundRect(
                4,
                20-bob,
                21,
                29-bob,
                5,5,
                p
        );

        // 身体

        color(teamColor);

        c.drawRoundRect(
                -23,
                -27,
                23,
                20,
                12,12,
                p
        );

        // 防弹衣

        roundArmor(c);

        // 手臂

        color(teamColor);

        c.drawRoundRect(
                -34,
                -22,
                -21,
                12,
                7,7,
                p
        );

        c.drawRoundRect(
                21,
                -22,
                34,
                12,
                7,7,
                p
        );

        // 枪

        color(0xFF151D27);

        c.drawRoundRect(
                -8,
                -48,
                8,
                -10,
                3,3,
                p
        );

        rect(
                c,
                -4,
                -62,
                4,
                -38,
                0xFF738493
        );

        // 头部

        circle(
                c,
                0,
                -37,
                15,
                0xFFFFC49F
        );

        // 头盔

        color(0xFF344858);

        c.drawArc(
                -16,
                -53,
                16,
                -24,
                180,
                180,
                true,
                p
        );

        rect(
                c,
                -16,
                -39,
                16,
                -34,
                0xFF263A4B
        );

        // 玩家标记

        if(isPlayer) {

            drawText(
                    c,
                    "YOU",
                    -18,
                    -77,
                    16,
                    Color.YELLOW
            );

        }

        c.restore();

        // 血条

        float barX=sx(x)-28;

        float barY=sy(y)-87;

        rect(
                c,
                barX,
                barY,
                barX+56,
                barY+8,
                0xFF202020
        );

        rect(
                c,
                barX,
                barY,
                barX+56*hpValue/100f,
                barY+8,
                GREEN
        );

    }

    private void roundArmor(Canvas c) {

        color(0xFF364C5C);

        c.drawRoundRect(
                -19,
                -22,
                19,
                17,
                6,6,
                p
        );

        rect(
                c,
                -14,
                -13,
                14,
                -8,
                0xFF91A8B7
        );

    }

    // ============================
    // 敌人绘制
    // ============================

    private void drawEnemies(Canvas c) {

        ArrayList<Enemy> sorted =
                new ArrayList<>(enemies);

        Collections.sort(
                sorted,
                (a,b)->Float.compare(
                        distance(
                                b.x,b.y,
                                player.x,player.y
                        ),
                        distance(
                                a.x,a.y,
                                player.x,player.y
                        )
                )
        );

        for(Enemy e : sorted) {

            drawCharacter(
                    c,
                    e.x,
                    e.y,
                    e.angle,
                    RED,
                    false,
                    e.animation,
                    e.hp
            );

            float x=sx(e.x);

            float y=sy(e.y);

            drawText(
                    c,
                    e.name,
                    x-25,
                    y-100,
                    16,
                    WHITE
            );

        }

    }

    // ============================
    // 子弹绘制
    // ============================

    private void drawBullets(Canvas c) {

        for(Bullet b : bullets) {

            float x=sx(b.x);

            float y=sy(b.y);

            if(b.enemy) {

                circle(
                        c,
                        x,
                        y,
                        7,
                        RED
                );

                circle(
                        c,
                        x,
                        y,
                        3,
                        Color.WHITE
                );

            } else {

                circle(
                        c,
                        x,
                        y,
                        8,
                        0xFFFFD45C
                );

                circle(
                        c,
                        x,
                        y,
                        4,
                        Color.WHITE
                );

            }

        }

    }

    // ============================
    // 粒子绘制
    // ============================

    private void drawParticles(Canvas c) {

        for(Particle a : particles) {

            float alpha =
                    Math.max(
                            0,
                            Math.min(
                                    255,
                                    (int)(a.life/.45f*255)
                            )
                    );

            p.setColor(
                    (alpha<<24) |
                    (a.color & 0x00FFFFFF)
            );

            c.drawCircle(
                    sx(a.x),
                    sy(a.y),
                    a.size,
                    p
            );

        }

    }

    // ============================
    // 玩家绘制
    // ============================

    private void drawPlayer(Canvas c) {

        drawCharacter(
                c,
                player.x,
                player.y,
                player.angle,
                BLUE,
                true,
                player.animation,
                hp
        );

    }

    // ============================
    // HUD
    // ============================

    private void drawHUD(Canvas c) {

        // 左上角生命

        drawPanel(
                c,
                12,
                12,
                230,
                75
        );

        drawText(
                c,
                "HP " + hp,
                25,
                43,
                22,
                GREEN
        );

        drawText(
                c,
                "护甲 " + armor,
                125,
                43,
                19,
                0xFF68D9FF
        );

        // 中间比分

        drawPanel(
                c,
                screenW/2-120,
                12,
                screenW/2+120,
                60
        );

        drawText(
                c,
                "BLUE " + blueScore,
                screenW/2-105,
                43,
                21,
                BLUE
        );

        drawText(
                c,
                "RED " + redScore,
                screenW/2+20,
                43,
                21,
                RED
        );

        // 右下角弹药

        drawPanel(
                c,
                screenW-210,
                screenH-100,
                screenW-15,
                screenH-15
        );

        drawText(
                c,
                "弹药",
                screenW-190,
                screenH-65,
                18,
                WHITE
        );

        drawText(
                c,
                ammo+"/"+reserveAmmo,
                screenW-190,
                screenH-35,
                25,
                0xFFFFD66D
        );

        // 准星

        p.setColor(Color.WHITE);

        p.setStrokeWidth(3);

        float cx=screenW/2;

        float cy=screenH/2;

        c.drawLine(
                cx-15,cy,
                cx-5,cy,
                p
        );

        c.drawLine(
                cx+5,cy,
                cx+15,cy,
                p
        );

        c.drawLine(
                cx,cy-15,
                cx,cy-5,
                p
        );

        c.drawLine(
                cx,cy+5,
                cx,cy+15,
                p
        );

        drawControls(c);

    }

    private void drawPanel(
            Canvas c,
            float l,
            float t,
            float r,
            float b
    ) {

        color(0xDD101D2B);

        c.drawRoundRect(
                l,t,r,b,
                12,12,
                p
        );

    }

    // ============================
    // 操作按钮
    // ============================

    private void drawControls(Canvas c) {

        float cx=90;

        float cy=screenH-105;

        // 摇杆底座

        circle(
                c,
                cx,
                cy,
                joystickRadius,
                0x558CCEFF
        );

        circle(
                c,
                cx+joystickX*45,
                cy+joystickY*45,
                29,
                0xFFB9E5FF
        );

        // 射击按钮

        drawButton(
                c,
                screenW-90,
                screenH-110,
                70,
                "射击",
                0xFFB83232
        );

        drawButton(
                c,
                screenW-90,
                screenH-205,
                55,
                "换弹",
                0xFF294F72
        );

        drawButton(
                c,
                screenW-90,
                screenH-280,
                55,
                sprinting?"停止":"冲刺",
                0xFF26765E
        );

    }

    private void drawButton(
            Canvas c,
            float x,
            float y,
            float size,
            String label,
            int color
    ) {

        color(color);

        c.drawRoundRect(
                x-size/2,
                y-size/2,
                x+size/2,
                y+size/2,
                12,12,
                p
        );

        p.setColor(Color.WHITE);

        p.setTextSize(19);

        p.setTypeface(
                Typeface.DEFAULT_BOLD
        );

        p.setTextAlign(Paint.Align.CENTER);

        c.drawText(
                label,
                x,
                y+7,
                p
        );

        p.setTextAlign(Paint.Align.LEFT);

    }

    // ============================
    // 主绘制
    // ============================

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        screenW=getWidth();

        screenH=getHeight();

        if(screenW<=0||screenH<=0) return;

        canvas.save();

        if(cameraShake>0) {

            canvas.translate(
                    (random.nextFloat()-.5f)*cameraShake,
                    (random.nextFloat()-.5f)*cameraShake
            );

        }

        drawMap(canvas);

        drawEnemies(canvas);

        drawBullets(canvas);

        drawParticles(canvas);

        drawPlayer(canvas);

        canvas.restore();

        drawHUD(canvas);

        if(gameOver) {

            drawGameOver(canvas);

        }

    }

    // ============================
    // 结束界面
    // ============================

    private void drawGameOver(Canvas c) {

        color(0xCC07111F);

        c.drawRect(
                0,0,
                screenW,screenH,
                p
        );

        drawText(
                c,
                "任务结束",
                screenW/2-85,
                screenH/2-40,
                36,
                0xFFFFD66D
        );

        drawText(
                c,
                "击败敌人：" + kills,
                screenW/2-70,
                screenH/2+10,
                22,
                WHITE
        );

        drawText(
                c,
                "点击屏幕返回大厅",
                screenW/2-105,
                screenH/2+65,
                19,
                0xFF8CDFFF
        );

    }

    private void finish(boolean win) {

        if(gameOver) return;

        gameOver=true;

        active=true;

        firing=false;

        joystickX=0;

        joystickY=0;

        if(mode != MainActivity.MODE_TRAINING) {

            if(win) {

                activity.totalWins++;

            } else {

                activity.totalLosses++;

            }

            activity.saveGame();

        }

        invalidate();

    }

    // ============================
    // 触摸操作
    // ============================

    @Override
    public boolean onTouchEvent(
            android.view.MotionEvent event
    ) {

        float x=event.getX();

        float y=event.getY();

        int action=event.getActionMasked();

        int index=event.getActionIndex();

        int id=event.getPointerId(index);

        if(gameOver) {

            if(action==MotionEvent.ACTION_DOWN) {

                active=false;

                activity.showMenu();

            }

            return true;

        }

        switch(action) {

            case MotionEvent.ACTION_DOWN:

            case MotionEvent.ACTION_POINTER_DOWN:

                handleTouchDown(x,y,id);

                break;

            case MotionEvent.ACTION_MOVE:

                for(int i=0;i<event.getPointerCount();i++) {

                    handleTouchMove(
                            event.getX(i),
                            event.getY(i),
                            event.getPointerId(i)
                    );

                }

                break;

            case MotionEvent.ACTION_UP:

            case MotionEvent.ACTION_POINTER_UP:

            case MotionEvent.ACTION_CANCEL:

                handleTouchUp(id);

                break;

        }

        invalidate();

        return true;

    }

    private final HashMap<Integer,float[]> touchMap =
            new HashMap<>();

    private void handleTouchDown(
            float x,
            float y,
            int id
    ) {

        touchMap.put(
                id,
                new float[]{x,y}
        );

        // 左下摇杆

        if(x<screenW*.35f && y>screenH*.55f) {

            updateJoystick(x,y);

            return;

        }

        // 右侧射击

        if(x>screenW-145 &&
                y>screenH-165 &&
                y<screenH-35) {

            firing=true;

            shoot();

            return;

        }

        // 换弹

        if(x>screenW-150 &&
                y>screenH-250 &&
                y<screenH-165) {

            reload();

            return;

        }

        // 冲刺

        if(x>screenW-150 &&
                y>screenH-330 &&
                y<screenH-245) {

            sprinting=!sprinting;

            return;

        }

        // 右侧拖动控制方向

        aimX=x;

        aimY=y;

    }

    private void handleTouchMove(
            float x,
            float y,
            int id
    ) {

        float[] origin=touchMap.get(id);

        if(origin==null) return;

        if(origin[0]<screenW*.35f &&
                origin[1]>screenH*.55f) {

            updateJoystick(x,y);

            return;

        }

        float dx=x-aimX;

        player.angle+=dx*.008f;

        player.angle=normalizeAngle(
                player.angle
        );

        aimX=x;

        aimY=y;

    }

    private void updateJoystick(
            float x,
            float y
    ) {

        float cx=90;

        float cy=screenH-105;

        float dx=x-cx;

        float dy=y-cy;

        float d=(float)Math.hypot(dx,dy);

        if(d>45) {

            dx=dx/d*45;

            dy=dy/d*45;

        }

        joystickX=dx/45;

        joystickY=dy/45;

    }

    private void handleTouchUp(int id) {

        float[] origin=touchMap.remove(id);

        if(origin==null) return;

        if(origin[0]<screenW*.35f &&
                origin[1]>screenH*.55f) {

            joystickX=0;

            joystickY=0;

        }

        if(origin[0]>screenW-145 &&
                origin[1]>screenH-165 &&
                origin[1]<screenH-35) {

            firing=false;

        }

    }

    // ============================
    // 游戏循环
    // ============================

    @Override
    public void computeScroll() {

        super.computeScroll();

        if(!active) return;

        long now=System.currentTimeMillis();

        float dt=Math.min(
                .05f,
                (now-lastTime)/1000f
        );

        lastTime=now;

        update(dt);

        invalidate();

        postInvalidateDelayed(16);

    }

    // ============================
    // 启动循环
    // ============================

    @Override
    protected void onAttachedToWindow() {

        super.onAttachedToWindow();

        active=true;

        lastTime=System.currentTimeMillis();

        invalidate();

        postInvalidate();

    }

}
