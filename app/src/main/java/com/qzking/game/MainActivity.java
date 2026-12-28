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

    // ==============================
    // QZKING V3.0
    // PART 1 START
    // ==============================

    static final String VERSION = "V3.0";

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

    static final int BG = 0xFF101827;
    static final int PANEL = 0xFF202D40;
    static final int CYAN = 0xFF43DFFF;

    static final int BLUE = 0xFF38A8FF;
    static final int RED = 0xFFFF5050;

    // 武器类别

    static final int SNIPER = 0;
    static final int RIFLE = 1;
    static final int PISTOL = 2;
    static final int KNIFE = 3;

    // 背包装备槽

    static final int SLOT_RIFLE = 0;
    static final int SLOT_SNIPER = 1;
    static final int SLOT_PISTOL = 2;
    static final int SLOT_KNIFE = 3;

    static final int[] SLOT_TYPES = {
        RIFLE, SNIPER, PISTOL, KNIFE
    };

    static final String[] SLOT_NAMES = {
        "突击步枪",
        "狙击枪",
        "手枪",
        "近战刀具"
    };

    // 游戏模式

    static final int MODE_SOLO = 0;
    static final int MODE_TEAM = 1;
    static final int MODE_ELIMINATION = 2;
    static final int MODE_SNIPER = 3;
    static final int MODE_PISTOL = 4;
    static final int MODE_KNIFE = 5;
    static final int MODE_TRAINING = 6;

    static final String[] MODE_NAMES = {
        "个人闯关",
        "5V5团队竞技",
        "5V5团队歼灭",
        "5V5狙击对决",
        "5V5手枪对决",
        "5V5近战竞技",
        "无限训练场"
    };

    // 竞技难度

    static final String[] TIERS = {
        "普通竞技",
        "中级竞技",
        "高级竞技"
    };

    // AI角色

    static final String[] AI_ROLES = {
        "突击兵",
        "狙击手",
        "防御兵",
        "支援兵",
        "近战兵"
    };

    // 全局数据

    final ArrayList<Weapon> weapons =
        new ArrayList<>();

    final ArrayList<Armor> armors =
        new ArrayList<>();

    SharedPreferences save;

    int points = 0;

    int totalWins = 0;
    int totalLosses = 0;
    int totalKills = 0;

    int armorIndex = 0;

    int selectedMode = MODE_TEAM;
    int selectedTier = 0;

    int[] loadout = {
        100, 0, 150, 170
    };

    GameView game;

    // A阶段：独立的3D武器详情检视视图。
    private Weapon3DView weapon3DView;

    // ==============================
    // 应用初始化
    // ==============================

    @Override
    public void onCreate(Bundle state) {

        super.onCreate(state);

        getWindow().addFlags(
            WindowManager.LayoutParams
                .FLAG_KEEP_SCREEN_ON
        );

        immersive();

        save = getSharedPreferences(
            "QZKING_SAVE",
            MODE_PRIVATE
        );

        createWeapons();
        createArmors();

        loadGame();

        showMenu();
    }

    @Override
    protected void onPause() {
        if (weapon3DView != null) {
            weapon3DView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (weapon3DView != null) {
            weapon3DView.onResume();
        }
    }

    /** 离开武器详情页时停止GL线程，避免后台继续渲染。 */
    private void closeWeapon3DPreview() {
        if (weapon3DView != null) {
            weapon3DView.onPause();
            weapon3DView = null;
        }
    }

    void immersive() {

        getWindow()
            .getDecorView()
            .setSystemUiVisibility(

                View.SYSTEM_UI_FLAG_FULLSCREEN |

                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |

                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |

                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |

                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |

                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );
    }

    // ==============================
    // 段位系统
    // ==============================

    int rank() {

        return Math.max(
            0,
            Math.min(6, points / 100)
        );
    }

    String rankName() {

        return RANKS[rank()];
    }

    boolean tierAllowed(int tier) {

        int r = rank();

        switch(tier) {

            case 0:
                return r <= 2;

            case 1:
                return r >= 2 && r <= 4;

            case 2:
                return r >= 4;

            default:
                return false;
        }
    }

    int defaultTier() {

        if(rank() >= 4) {

            return 2;
        }

        if(rank() >= 2) {

            return 1;
        }

        return 0;
    }

    int nextRankPoints() {

        if(rank() >= 6) {

            return 0;
        }

        return (rank() + 1) * 100 - points;
    }

    // ==============================
    // 武器数据结构
    // ==============================

    class Weapon {

        int id;
        int grade;
        int type;

        int damage;
        int magazine;
        int interval;
        int reloadTime;

        int style;
        int skin;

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
            skin = id % 8;

            switch(type) {

                case SNIPER:

                    damage = 55 + grade * 5;
                    magazine = 5;
                    interval = 850;
                    reloadTime = 1600;
                    range = 1100;

                    break;

                case RIFLE:

                    damage = 20 + grade * 3;
                    magazine = 30;
                    interval = 140;
                    reloadTime = 1300;
                    range = 650;

                    break;

                case PISTOL:

                    damage = 25 + grade * 3;
                    magazine = 12;
                    interval = 300;
                    reloadTime = 1000;
                    range = 450;

                    break;

                case KNIFE:

                    damage = 40 + grade * 5;
                    magazine = 0;
                    interval = 500;
                    reloadTime = 0;
                    range = 85;

                    break;
            }
        }

        String typeName() {

            switch(type) {

                case SNIPER:
                    return "狙击枪";

                case RIFLE:
                    return "突击步枪";

                case PISTOL:
                    return "手枪";

                default:
                    return "近战刀具";
            }
        }

        boolean unlocked() {

            return grade <= rank();
        }
    }

    // ==============================
    // 防具数据结构
    // ==============================

    class Armor {

        String name;

        int id;
        int durability;
        int unlockRank;
        int color;

        float reduction;

        Armor(
            int id,
            String name,
            int durability,
            float reduction,
            int unlockRank,
            int color
        ) {

            this.id = id;
            this.name = name;
            this.durability = durability;
            this.reduction = reduction;
            this.unlockRank = unlockRank;
            this.color = color;
        }

        boolean unlocked() {

            return rank() >= unlockRank;
        }
    }

    void createArmors() {

        armors.clear();

        armors.add(

            new Armor(
                0,
                "普通防弹衣",
                50,
                0.20f,
                0,
                0xFF82918A
            )
        );

        armors.add(

            new Armor(
                1,
                "重级防弹衣",
                100,
                0.35f,
                2,
                0xFF4088DD
            )
        );

        armors.add(

            new Armor(
                2,
                "高级防弹衣",
                150,
                0.50f,
                4,
                0xFFFFC342
            )
        );
    }

    Armor currentArmor() {

        return armors.get(armorIndex);
    }

    // ==============================
    // 创建200种武器
    // ==============================

    void addWeapons(
        String prefix,
        int type,
        String names,
        int[] distribution
    ) {

        String[] list = names.split(",");

        int expected = 0;

        for(int n : distribution) {

            expected += n;
        }

        if(list.length != expected) {

            throw new IllegalStateException(
                prefix + " 武器数据数量错误"
            );
        }

        int index = 0;

        for(int grade = 0;
            grade < 7;
            grade++) {

            for(int j = 0;
                j < distribution[grade];
                j++) {

                String number = String.format(
                    Locale.US,
                    "%02d",
                    index + 1
                );

                weapons.add(

                    new Weapon(
                        weapons.size() + 1,
                        prefix + "-" + number +
                        " " + list[index],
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

            "S",
            SNIPER,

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

            new int[]{
                10,10,15,15,20,20,10
            }
        );

        // 50种突击步枪

        addWeapons(

            "AR",
            RIFLE,

            "铁拳,废土,灰熊,野火,黑石," +

            "猎豹,野狼,战犬,赤蛇,沙暴," +

            "银狼,狂风,火狐,雷蛇,黑虎,冰狼,战鹰," +

            "暗刃,赤焰,风雷,银龙,夜魔,狂鲨,铁甲,雷暴," +

            "星火,苍龙,炎龙,冰魄,雷神," +
            "黑骑士,白骑士,暗夜之刃,机械战神,末日先锋," +

            "黄金战龙,烈焰战神,冰霜巨龙,雷霆骑士," +
            "暗黑天使,星空先锋,虚空战士,地狱火," +
            "永恒守卫,混沌先锋," +

            "创世战神,至尊龙皇,银河主宰," +
            "无限风暴,王者之怒",

            new int[]{
                5,5,7,8,10,10,5
            }
        );

        // 20种手枪

        addWeapons(

            "P",
            PISTOL,

            "小铁拳,灰影,黑蛇,赤蝎," +

            "银蛇,沙鹰,夜狐," +

            "冰刺,雷鸣,黑鹰," +

            "火凤凰,银色裁决,幽灵之牙,赤龙之息," +

            "黄金之鹰,雷神之怒,暗夜审判,星辰之光," +

            "神罚,王者裁决",

            new int[]{
                2,2,3,3,4,4,2
            }
        );

        // 30种近战刀具

        addWeapons(

            "K",
            KNIFE,

            "铁片刀,生锈小刀,废土短刀," +

            "普通匕首,黑铁短刀,猎人之刃," +

            "银色匕首,蝴蝶之刃,狼牙刀,黑蛇之刃," +

            "赤蝎之刃,暗影爪刀,寒冰短刀,烈焰战刀," +

            "银月弯刀,雷霆之刃,黑曜战刀,赤龙战刃," +
            "幽灵双刃,冰霜之牙," +

            "黄金龙刃,凤凰之刃,暗夜魔刃,天使之翼," +
            "深渊魔刀,星空之刃," +

            "神龙裁决,混沌魔刃,创世神剑,王者永恒之刃",

            new int[]{
                3,3,4,4,6,6,4
            }
        );

        if(weapons.size() != 200) {

            throw new IllegalStateException(
                "武器总数必须为200"
            );
        }
    }

    // ==============================
    // 四武器背包
    // ==============================

    int firstWeapon(int type) {

        for(int i = 0;
            i < weapons.size();
            i++) {

            Weapon w = weapons.get(i);

            if(w.type == type &&
               w.grade == 0) {

                return i;
            }
        }

        return 0;
    }

    int slotForType(int type) {

        for(int i = 0; i < 4; i++) {

            if(SLOT_TYPES[i] == type) {

                return i;
            }
        }

        return 0;
    }

    Weapon getSlotWeapon(int slot) {

        return weapons.get(loadout[slot]);
    }

    boolean equipWeapon(int index) {

        if(index < 0 ||
           index >= weapons.size()) {

            return false;
        }

        Weapon w = weapons.get(index);

        if(!w.unlocked()) {

            return false;
        }

        int slot = slotForType(w.type);

        loadout[slot] = index;

        saveGame();

        return true;
    }

    boolean equipArmor(int index) {

        if(index < 0 ||
           index >= armors.size()) {

            return false;
        }

        if(!armors.get(index).unlocked()) {

            return false;
        }

        armorIndex = index;

        saveGame();

        return true;
    }

    // ==============================
    // 装备检查
    // ==============================

    void validateLoadout() {

        for(int i = 0; i < 4; i++) {

            int index = loadout[i];

            boolean valid =
                index >= 0 &&
                index < weapons.size();

            if(valid) {

                Weapon w = weapons.get(index);

                valid =
                    w.type == SLOT_TYPES[i] &&
                    w.unlocked();
            }

            if(!valid) {

                loadout[i] =
                    firstWeapon(SLOT_TYPES[i]);
            }
        }

        if(armorIndex < 0 ||
           armorIndex >= armors.size()) {

            armorIndex = 0;
        }

        if(!armors.get(armorIndex).unlocked()) {

            armorIndex = 0;
        }
    }

    // ==============================
    // 独立弹药数据
    // ==============================

    class WeaponState {

        Weapon weapon;

        int ammo;

        boolean reloading = false;

        long reloadUntil = 0;
        long lastShot = 0;

        WeaponState(Weapon weapon) {

            this.weapon = weapon;

            ammo = weapon.magazine;
        }

        void reset() {

            ammo = weapon.magazine;

            reloading = false;
            reloadUntil = 0;
            lastShot = 0;
        }

        void beginReload(long now) {

            if(weapon.type == KNIFE) {

                return;
            }

            if(reloading || ammo > 0) {

                return;
            }

            reloading = true;

            reloadUntil =
                now + weapon.reloadTime;
        }

        void update(long now) {

            if(reloading &&
               now >= reloadUntil) {

                ammo = weapon.magazine;

                reloading = false;
            }
        }

        float reloadProgress(long now) {

            if(!reloading ||
               weapon.reloadTime <= 0) {

                return 1;
            }

            float progress =
                1f -
                (reloadUntil - now) /
                (float)weapon.reloadTime;

            return Math.max(
                0f,
                Math.min(1f, progress)
            );
        }

        String ammoText() {

            if(weapon.type == KNIFE) {

                return "∞";
            }

            if(reloading) {

                return "换弹中";
            }

            return ammo + "/" +
                weapon.magazine;
        }
    }

    // ==============================
    // 游戏存档
    // ==============================

    void loadGame() {

        points = Math.max(
            0,
            save.getInt("points", 0)
        );

        totalWins = save.getInt(
            "totalWins", 0
        );

        totalLosses = save.getInt(
            "totalLosses", 0
        );

        totalKills = save.getInt(
            "totalKills", 0
        );

        armorIndex = save.getInt(
            "armorIndex", 0
        );

        for(int i = 0; i < 4; i++) {

            loadout[i] = save.getInt(
                "slot_" + i,
                firstWeapon(SLOT_TYPES[i])
            );
        }

        // 兼容V2旧版装备存档

        if(!save.getBoolean(
            "v3_migrated", false
        )) {

            int old = save.getInt(
                "equipped", -1
            );

            if(old >= 0 &&
               old < weapons.size()) {

                Weapon w = weapons.get(old);

                if(w.unlocked()) {

                    loadout[
                        slotForType(w.type)
                    ] = old;
                }
            }
        }

        selectedMode = save.getInt(
            "selectedMode",
            MODE_TEAM
        );

        if(selectedMode < 0 ||
           selectedMode >= MODE_NAMES.length) {

            selectedMode = MODE_TEAM;
        }

        selectedTier = save.getInt(
            "selectedTier",
            defaultTier()
        );

        if(!tierAllowed(selectedTier)) {

            selectedTier = defaultTier();
        }

        validateLoadout();

        saveGame();
    }

    void saveGame() {

        SharedPreferences.Editor editor =
            save.edit();

        editor.putInt(
            "points", points
        );

        editor.putInt(
            "totalWins", totalWins
        );

        editor.putInt(
            "totalLosses", totalLosses
        );

        editor.putInt(
            "totalKills", totalKills
        );

        editor.putInt(
            "armorIndex", armorIndex
        );

        editor.putInt(
            "selectedMode", selectedMode
        );

        editor.putInt(
            "selectedTier", selectedTier
        );

        for(int i = 0; i < 4; i++) {

            editor.putInt(
                "slot_" + i,
                loadout[i]
            );
        }

        editor.putBoolean(
            "v3_migrated", true
        );

        editor.apply();
    }

    // PART 1 END - QZKING V3.0

// ==========================================
    // QZKING V3.0
    // PART 2
    // 武器模型、人物模型、防具模型
    // ==========================================

    // ==============================
    // 绘图工具
    // ==============================

    Paint paint = new Paint(
        Paint.ANTI_ALIAS_FLAG
    );

    Paint strokePaint = new Paint(
        Paint.ANTI_ALIAS_FLAG
    );

    void fill(Canvas c, int color) {

        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);

    }

    void stroke(
        Canvas c,
        int color,
        float width
    ) {

        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);

    }

    void text(
        Canvas c,
        String value,
        float x,
        float y,
        float size,
        int color
    ) {

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTypeface(
            Typeface.create(
                "sans-serif",
                Typeface.BOLD
            )
        );

        c.drawText(value, x, y, paint);

    }

    void roundRect(
        Canvas c,
        float left,
        float top,
        float right,
        float bottom,
        float radius,
        int color
    ) {

        fill(c, color);

        c.drawRoundRect(
            left,
            top,
            right,
            bottom,
            radius,
            radius,
            paint
        );

    }

    // ==============================
    // 武器颜色系统
    // ==============================

    int weaponColor(Weapon w) {

        int[] colors = {

            0xFF777777,
            0xFFB4B4B4,
            0xFF42C978,
            0xFF319CFF,
            0xFFB85BFF,
            0xFFFFC13B,
            0xFFFF4242

        };

        return colors[
            Math.max(
                0,
                Math.min(6, w.grade)
            )
        ];

    }

    int metalColor(int style) {

        int[] colors = {

            0xFF343A43,
            0xFF606C79,
            0xFF775D43,
            0xFF343E35,
            0xFF704B4B,
            0xFF303B58,
            0xFF6D6D79,
            0xFF7D6639,
            0xFF393939,
            0xFF515C69

        };

        return colors[
            Math.floorMod(style, colors.length)
        ];

    }

    // ==============================
    // 武器图标
    // ==============================

    void drawWeaponIcon(
        Canvas c,
        Weapon w,
        RectF box,
        boolean selected
    ) {

        c.save();

        float cx = box.centerX();
        float cy = box.centerY();

        float scale = Math.min(
            box.width() / 180f,
            box.height() / 100f
        );

        c.translate(cx, cy);
        c.scale(scale, scale);

        int body = metalColor(w.style);

        int edge = 0xFF151A21;

        int accent = weaponColor(w);

        // 选中光效

        if(selected) {

            stroke(c, accent, 5);

            c.drawRoundRect(
                -88, -39,
                88, 39,
                10, 10,
                paint
            );

        }

        switch(w.type) {

            case RIFLE:

                drawRifleModel(
                    c, w, body, edge, accent
                );

                break;

            case SNIPER:

                drawSniperModel(
                    c, w, body, edge, accent
                );

                break;

            case PISTOL:

                drawPistolModel(
                    c, w, body, edge, accent
                );

                break;

            case KNIFE:

                drawKnifeModel(
                    c, w, body, edge, accent
                );

                break;

        }

        c.restore();

    }

    // ==============================
    // 突击步枪模型
    // ==============================

    void drawRifleModel(
        Canvas c,
        Weapon w,
        int body,
        int edge,
        int accent
    ) {

        // 枪托

        fill(c, body);

        Path stock = new Path();

        stock.moveTo(-82, -9);
        stock.lineTo(-55, -12);
        stock.lineTo(-49, 12);
        stock.lineTo(-82, 9);
        stock.close();

        c.drawPath(stock, paint);

        // 主枪身

        roundRect(
            c,
            -58, -14,
            49, 14,
            5,
            body
        );

        // 上机匣

        roundRect(
            c,
            -43, -18,
            45, -8,
            3,
            0xFF777E87
        );

        // 枪管

        roundRect(
            c,
            42, -5,
            82, 5,
            2,
            0xFF292E36
        );

        // 枪口

        roundRect(
            c,
            76, -7,
            88, 7,
            2,
            0xFF11151B
        );

        // 弹匣

        fill(c, 0xFF272D34);

        Path magazine = new Path();

        magazine.moveTo(-12, 10);
        magazine.lineTo(14, 10);
        magazine.lineTo(19, 38);
        magazine.lineTo(-7, 38);
        magazine.close();

        c.drawPath(magazine, paint);

        // 握把

        roundRect(
            c,
            20, 10,
            35, 29,
            3,
            body
        );

        // 护木

        roundRect(
            c,
            7, -12,
            40, 12,
            3,
            0xFF414953
        );

        // 导轨

        roundRect(
            c,
            -28, -22,
            33, -18,
            2,
            accent
        );

        // 瞄准器

        fill(c, 0xFF171C22);

        c.drawCircle(
            -28, -27, 4, paint
        );

        c.drawCircle(
            30, -27, 4, paint
        );

        // 扳机

        stroke(c, 0xFF171C22, 3);

        c.drawArc(
            -3, -4,
            17, 18,
            0, 180,
            false,
            paint
        );

        // 装饰线

        roundRect(
            c,
            -46, 3,
            40, 5,
            1,
            accent
        );

        // 不同枪型的个性化造型

        if(w.style % 3 == 0) {

            roundRect(
                c,
                -65, -19,
                -42, -14,
                2,
                accent
            );

        }

        if(w.style % 3 == 1) {

            roundRect(
                c,
                10, -27,
                35, -19,
                3,
                0xFF171C22
            );

        }

        if(w.style % 3 == 2) {

            stroke(c, accent, 3);

            c.drawCircle(
                0, 0, 9, paint
            );

        }

    }

    // ==============================
    // 狙击枪模型
    // ==============================

    void drawSniperModel(
        Canvas c,
        Weapon w,
        int body,
        int edge,
        int accent
    ) {

        // 长枪托

        fill(c, body);

        Path stock = new Path();

        stock.moveTo(-87, -12);
        stock.lineTo(-48, -16);
        stock.lineTo(-42, 13);
        stock.lineTo(-87, 10);
        stock.close();

        c.drawPath(stock, paint);

        // 主枪身

        roundRect(
            c,
            -55, -11,
            50, 11,
            4,
            body
        );

        // 长枪管

        roundRect(
            c,
            43, -4,
            91, 4,
            2,
            0xFF242A33
        );

        // 枪口制退器

        roundRect(
            c,
            82, -9,
            98, 9,
            2,
            0xFF171C23
        );

        // 狙击镜底座

        roundRect(
            c,
            -20, -21,
            27, -13,
            3,
            0xFF222830
        );

        // 狙击镜主体

        roundRect(
            c,
            -29, -35,
            35, -18,
            7,
            0xFF303A48
        );

        // 镜片

        fill(c, 0xFF58CFFF);

        c.drawCircle(
            -25, -26, 7, paint
        );

        c.drawCircle(
            31, -26, 7, paint
        );

        // 镜片反光

        fill(c, 0xFFFFFFFF);

        c.drawCircle(
            -27, -28, 2, paint
        );

        // 弹匣

        roundRect(
            c,
            -6, 9,
            12, 34,
            3,
            0xFF242A32
        );

        // 握把

        roundRect(
            c,
            23, 8,
            38, 26,
            3,
            body
        );

        // 枪托支架

        roundRect(
            c,
            -82, 8,
            -48, 15,
            3,
            0xFF262D36
        );

        // 狙击枪特殊装饰

        stroke(c, accent, 3);

        c.drawLine(
            -43, 0,
            40, 0,
            paint
        );

        if(w.style % 2 == 0) {

            fill(c, accent);

            c.drawCircle(
                0, -27, 3, paint
            );

        }

    }

    // ==============================
    // 手枪模型
    // ==============================

    void drawPistolModel(
        Canvas c,
        Weapon w,
        int body,
        int edge,
        int accent
    ) {

        // 手枪枪身

        roundRect(
            c,
            -52, -15,
            52, 9,
            5,
            body
        );

        // 枪管

        roundRect(
            c,
            12, -18,
            57, -9,
            3,
            0xFF242A33
        );

        // 枪口

        roundRect(
            c,
            49, -19,
            61, -8,
            2,
            0xFF12171D
        );

        // 握把

        Path grip = new Path();

        grip.moveTo(-20, 7);
        grip.lineTo(12, 7);
        grip.lineTo(21, 43);
        grip.lineTo(-12, 43);
        grip.close();

        fill(c, 0xFF303841);

        c.drawPath(grip, paint);

        // 弹匣

        roundRect(
            c,
            -5, 19,
            4, 40,
            2,
            0xFF171C22
        );

        // 击锤

        roundRect(
            c,
            -47, -23,
            -32, -14,
            2,
            0xFF151A20
        );

        // 瞄准器

        fill(c, accent);

        c.drawCircle(
            35, -23, 3, paint
        );

        // 扳机护圈

        stroke(c, 0xFF171C22, 3);

        c.drawOval(
            -13, -2,
            12, 19,
            paint
        );

        // 装饰

        roundRect(
            c,
            -43, -8,
            -23, -5,
            1,
            accent
        );

    }

    // ==============================
    // 刀具模型
    // ==============================

    void drawKnifeModel(
        Canvas c,
        Weapon w,
        int body,
        int edge,
        int accent
    ) {

        // 刀柄

        roundRect(
            c,
            -85, -9,
            -34, 9,
            6,
            0xFF292E36
        );

        // 握柄纹路

        stroke(c, accent, 2);

        for(int i = 0; i < 4; i++) {

            c.drawLine(
                -78 + i * 10,
                -7,
                -70 + i * 10,
                7,
                paint
            );

        }

        // 刀身

        Path blade = new Path();

        blade.moveTo(-35, -8);
        blade.lineTo(47, -8);
        blade.lineTo(91, 0);
        blade.lineTo(47, 8);
        blade.lineTo(-35, 8);

        blade.close();

        fill(c, body);

        c.drawPath(blade, paint);

        // 刀刃

        stroke(c, 0xFFE4F4FF, 2);

        c.drawLine(
            -31, -5,
            80, 0,
            paint
        );

        // 护手

        roundRect(
            c,
            -42, -15,
            -32, 15,
            3,
            accent
        );

        // 装饰

        if(w.style % 2 == 0) {

            stroke(c, accent, 3);

            c.drawLine(
                10, -7,
                50, 0,
                paint
            );

        }

    }

    // ==============================
    // 防弹衣模型
    // ==============================

    void drawArmorModel(
        Canvas c,
        Armor armor,
        RectF box,
        boolean selected
    ) {

        c.save();

        float scale = Math.min(
            box.width() / 110f,
            box.height() / 130f
        );

        c.translate(
            box.centerX(),
            box.centerY()
        );

        c.scale(scale, scale);

        int color = armor.color;

        if(selected) {

            stroke(c, CYAN, 4);

            c.drawRoundRect(
                -53, -63,
                53, 63,
                12, 12,
                paint
            );

        }

        // 左右肩带

        roundRect(
            c,
            -35, -59,
            -18, -32,
            5,
            0xFF303841
        );

        roundRect(
            c,
            18, -59,
            35, -32,
            5,
            0xFF303841
        );

        // 主体

        Path vest = new Path();

        vest.moveTo(-35, -48);
        vest.lineTo(35, -48);
        vest.lineTo(46, -20);
        vest.lineTo(38, 48);
        vest.lineTo(-38, 48);
        vest.lineTo(-46, -20);

        vest.close();

        fill(c, color);

        c.drawPath(vest, paint);

        // 防护板

        roundRect(
            c,
            -27, -31,
            27, 27,
            7,
            0xFF333E4B
        );

        // 防护板纹理

        stroke(c, 0xFFB7C8D8, 2);

        c.drawLine(
            -20, -22,
            20, -22,
            paint
        );

        c.drawLine(
            -20, -12,
            20, -12,
            paint
        );

        // 侧面弹药袋

        roundRect(
            c,
            -42, 0,
            -28, 28,
            3,
            0xFF252D36
        );

        roundRect(
            c,
            28, 0,
            42, 28,
            3,
            0xFF252D36
        );

        // 腰带

        roundRect(
            c,
            -40, 34,
            40, 44,
            3,
            0xFF1B222B
        );

        // 品质标记

        fill(c, weaponColor(
            new Weapon(
                armor.id + 1,
                armor.name,
                RIFLE,
                armor.unlockRank
            )
        ));

        c.drawCircle(
            0, 0, 6, paint
        );

        c.restore();

    }

    // ==============================
    // 人物模型
    // ==============================

    void drawCharacter(
        Canvas c,
        float x,
        float y,
        float size,
        boolean enemy,
        boolean player,
        int role,
        int health,
        int armorValue
    ) {

        c.save();

        c.translate(x, y);

        float s = size / 50f;

        c.scale(s, s);

        int mainColor =
            enemy ? RED : BLUE;

        if(player) {

            mainColor = 0xFF40E8B5;

        }

        // 地面阴影

        fill(c, 0x55000000);

        c.drawOval(
            -29, 18,
            29, 35,
            paint
        );

        // 双腿

        roundRect(
            c,
            -17, 4,
            -6, 27,
            5,
            0xFF222A35
        );

        roundRect(
            c,
            6, 4,
            17, 27,
            5,
            0xFF222A35
        );

        // 靴子

        roundRect(
            c,
            -21, 21,
            -5, 31,
            4,
            0xFF111820
        );

        roundRect(
            c,
            5, 21,
            21, 31,
            4,
            0xFF111820
        );

        // 身体

        fill(c, mainColor);

        c.drawRoundRect(
            -22, -16,
            22, 17,
            10, 10,
            paint
        );

        // 防弹衣

        int vestColor =
            armorValue >= 120
                ? 0xFFFFC342
                : armorValue >= 70
                    ? 0xFF399BDF
                    : 0xFF75827C;

        roundRect(
            c,
            -18, -12,
            18, 13,
            5,
            vestColor
        );

        // 防弹衣胸前标记

        fill(c, 0xFF202A35);

        c.drawCircle(
            0, -2, 4, paint
        );

        // 手臂

        roundRect(
            c,
            -34, -12,
            -22, 8,
            5,
            mainColor
        );

        roundRect(
            c,
            22, -12,
            34, 8,
            5,
            mainColor
        );

        // 头部

        fill(c, 0xFFFFC9A5);

        c.drawCircle(
            0, -28, 12, paint
        );

        // 头盔

        fill(c, 0xFF333F4C);

        c.drawArc(
            -13, -42,
            13, -21,
            180, 180,
            true,
            paint
        );

        // 角色特殊标记

        int roleColor = 0xFFFFFFFF;

        switch(role) {

            case 0:
                roleColor = 0xFFFF8B43;
                break;

            case 1:
                roleColor = 0xFFB86CFF;
                break;

            case 2:
                roleColor = 0xFF4BA9FF;
                break;

            case 3:
                roleColor = 0xFF45E5A3;
                break;

            case 4:
                roleColor = 0xFFFF5050;
                break;

        }

        fill(c, roleColor);

        c.drawCircle(
            0, 0, 4, paint
        );

        // 玩家标识

        if(player) {

            text(
                c,
                "YOU",
                -16,
                -49,
                10,
                0xFFFFFFFF
            );

        }

        // 血条

        fill(c, 0xFF333333);

        c.drawRoundRect(
            -26, -57,
            26, -51,
            3, 3,
            paint
        );

        fill(c, 0xFF48E57D);

        float hp = Math.max(
            0,
            Math.min(100, health)
        );

        c.drawRoundRect(
            -26, -57,
            -26 + 52 * hp / 100f,
            -51,
            3, 3,
            paint
        );

        c.restore();

    }

    // ==============================
    // 武器名称标签
    // ==============================

    void drawWeaponLabel(
        Canvas c,
        Weapon weapon,
        float x,
        float y
    ) {

        roundRect(
            c,
            x,
            y,
            x + 170,
            y + 34,
            7,
            PANEL
        );

        text(
            c,
            weapon.name,
            x + 9,
            y + 23,
            15,
            weaponColor(weapon)
        );

    }

    // ==============================
    // 防具耐久显示
    // ==============================

    void drawArmorBar(
        Canvas c,
        float x,
        float y,
        float width,
        int current,
        int maximum
    ) {

        roundRect(
            c,
            x,
            y,
            x + width,
            y + 12,
            5,
            0xFF343C49
        );

        float ratio =
            maximum <= 0
                ? 0
                : Math.max(
                    0,
                    Math.min(
                        1,
                        current / (float)maximum
                    )
                );

        int color =
            ratio > 0.6f
                ? 0xFF40C9FF
                : ratio > 0.3f
                    ? 0xFFFFC342
                    : 0xFFFF5050;

        if(ratio > 0) {

            roundRect(
                c,
                x,
                y,
                x + width * ratio,
                y + 12,
                5,
                color
            );

        }

    }

    // ==============================
    // 武器评级标签
    // ==============================

    void drawGrade(
        Canvas c,
        Weapon w,
        float x,
        float y
    ) {

        int color =
            COLORS[w.grade];

        roundRect(
            c,
            x,
            y,
            x + 35,
            y + 30,
            7,
            color
        );

        text(
            c,
            GRADES[w.grade],
            x + 10,
            y + 21,
            17,
            0xFFFFFFFF
        );

    }

    // ==============================
    // PART 2 END
    // ==========================================

    // ==========================================
    // QZKING V3.0
    // PART 3 START
    // 游戏大厅、武器仓库、战术背包
    // ==========================================

    // ==============================
    // 页面基础组件
    // ==============================

    LinearLayout createPage() {

        LinearLayout root =
            new LinearLayout(this);

        root.setOrientation(
            LinearLayout.VERTICAL
        );

        root.setPadding(16, 12, 16, 12);

        root.setBackgroundColor(BG);

        return root;
    }

    TextView createLabel(
        String value,
        int size,
        int color
    ) {

        TextView t = new TextView(this);

        t.setText(value);

        t.setTextSize(size);

        t.setTextColor(color);

        t.setGravity(Gravity.CENTER);

        t.setPadding(6, 8, 6, 8);

        return t;
    }

    Button createButton(
        String value,
        Runnable action
    ) {

        Button b = new Button(this);

        b.setText(value);

        b.setTextColor(Color.WHITE);

        b.setTextSize(15);

        b.setBackgroundTintList(
            android.content.res.ColorStateList
                .valueOf(PANEL)
        );

        b.setOnClickListener(v -> action.run());

        return b;
    }

    void addButton(
        LinearLayout root,
        String value,
        Runnable action
    ) {

        root.addView(
            createButton(value, action),
            new LinearLayout.LayoutParams(
                -1, 55
            )
        );
    }

    void addSpace(
        LinearLayout root,
        int height
    ) {

        View space = new View(this);

        root.addView(
            space,
            new LinearLayout.LayoutParams(
                -1, height
            )
        );
    }

    // ==============================
    // 游戏大厅
    // ==============================

    void showMenu() {

        closeWeapon3DPreview();

        if(game != null) {

            game.active = false;

            game = null;
        }

        LinearLayout root = createPage();

        TextView title = createLabel(
            "QZKING",
            36,
            CYAN
        );

        root.addView(title);

        root.addView(
            createLabel(
                "TACTICAL COMBAT  V3.0",
                13,
                Color.LTGRAY
            )
        );

        addSpace(root, 8);

        // 段位卡片

        LinearLayout rankCard =
            new LinearLayout(this);

        rankCard.setOrientation(
            LinearLayout.VERTICAL
        );

        rankCard.setBackgroundColor(PANEL);

        rankCard.addView(
            createLabel(
                rankName(),
                27,
                COLORS[rank()]
            )
        );

        rankCard.addView(
            createLabel(
                "当前积分：" + points +
                "    下一段位还需：" +
                nextRankPoints() + "分",
                15,
                Color.WHITE
            )
        );

        root.addView(rankCard);

        addSpace(root, 8);

        // 统计数据

        root.addView(
            createLabel(
                "胜利 " + totalWins +
                "     失败 " + totalLosses +
                "     击败 " + totalKills,
                14,
                Color.WHITE
            )
        );

        addSpace(root, 10);

        // 游戏模式

        root.addView(
            createLabel(
                "选择游戏模式",
                22,
                Color.WHITE
            )
        );

        ScrollView scroll =
            new ScrollView(this);

        LinearLayout modes =
            new LinearLayout(this);

        modes.setOrientation(
            LinearLayout.VERTICAL
        );

        scroll.addView(modes);

        String[] descriptions = {

            "单人挑战AI，逐关完成任务",

            "蓝队5人 VS 红队5人，率先达到30次击败",

            "5V5团队歼灭，采用回合制比赛",

            "5V5狙击枪对决",

            "5V5手枪对决",

            "5V5刀具近战对决",

            "无限时间，自由测试武器"
        };

        for(int i = 0;
            i < MODE_NAMES.length;
            i++) {

            final int mode = i;

            LinearLayout card =
                new LinearLayout(this);

            card.setOrientation(
                LinearLayout.VERTICAL
            );

            card.setPadding(
                10, 8, 10, 8
            );

            card.setBackgroundColor(
                mode == selectedMode
                    ? 0xFF29465E
                    : PANEL
            );

            TextView name =
                createLabel(
                    MODE_NAMES[i],
                    19,
                    mode == selectedMode
                        ? CYAN
                        : Color.WHITE
                );

            TextView desc =
                createLabel(
                    descriptions[i],
                    12,
                    Color.LTGRAY
                );

            card.addView(name);
            card.addView(desc);

            card.setOnClickListener(v -> {

                selectedMode = mode;

                saveGame();

                showMenu();
            });

            modes.addView(
                card,
                new LinearLayout.LayoutParams(
                    -1, 85
                )
            );
        }

        root.addView(
            scroll,
            new LinearLayout.LayoutParams(
                -1, 0, 1
            )
        );

        addSpace(root, 8);

        // 按钮区域

        addButton(
            root,
            "开始游戏",
            this::confirmStartGame
        );

        addButton(
            root,
            "战术背包",
            this::showBackpack
        );

        addButton(
            root,
            "武器仓库",
            this::showWeapons
        );

        addButton(
            root,
            "防具装备",
            this::showArmors
        );

        setContentView(root);

        immersive();
    }

    // ==============================
    // 竞技模式确认
    // ==============================

    void confirmStartGame() {

        if(selectedMode != MODE_TRAINING) {

            selectedTier = defaultTier();

            if(!tierAllowed(selectedTier)) {

                new AlertDialog.Builder(this)
                    .setTitle("段位限制")
                    .setMessage(
                        "当前段位不能进入该竞技模式。"
                    )
                    .setPositiveButton("确定", null)
                    .show();

                return;
            }
        }

        String message =
            "游戏模式：" +
            MODE_NAMES[selectedMode] +
            "\n当前段位：" +
            rankName() +
            "\n当前防具：" +
            currentArmor().name +
            "\n\n";

        if(selectedMode == MODE_TEAM ||
           selectedMode == MODE_ELIMINATION) {

            message +=
                "蓝队：你 + 4名AI队友\n" +
                "红队：5名AI敌人";

        } else if(selectedMode == MODE_TRAINING) {

            message +=
                "无限训练，不增加竞技积分";

        } else {

            message +=
                "确认进入战场？";
        }

        new AlertDialog.Builder(this)

            .setTitle("进入战场")

            .setMessage(message)

            .setNegativeButton("取消", null)

            .setPositiveButton(
                "开始",
                (d, w) -> startGame(selectedMode)
            )

            .show();
    }

    // ==============================
    // 武器预览组件
    // ==============================

    class WeaponPreview extends View {

        Weapon weapon;

        boolean selected;

        Paint previewPaint =
            new Paint(
                Paint.ANTI_ALIAS_FLAG
            );

        WeaponPreview(
            Context context,
            Weapon weapon
        ) {

            super(context);

            this.weapon = weapon;
        }

        @Override
        protected void onDraw(Canvas c) {

            super.onDraw(c);

            c.drawColor(0xFF172234);

            float w = getWidth();
            float h = getHeight();

            previewPaint.setColor(0xFF26364A);

            previewPaint.setStrokeWidth(1);

            for(int x = 0; x < w; x += 25) {

                c.drawLine(
                    x, 0, x, h,
                    previewPaint
                );
            }

            for(int y = 0; y < h; y += 25) {

                c.drawLine(
                    0, y, w, y,
                    previewPaint
                );
            }

            drawWeaponIcon(
                c,
                weapon,
                new RectF(
                    5,
                    5,
                    w - 5,
                    h - 5
                ),
                selected
            );
        }
    }

    // ==============================
    // 武器仓库
    // ==============================

    void showWeapons() {

        closeWeapon3DPreview();

        LinearLayout root =
            createPage();

        root.addView(
            createLabel(
                "武器仓库",
                28,
                CYAN
            )
        );

        root.addView(
            createLabel(
                "共200种武器",
                14,
                Color.WHITE
            )
        );

        // 武器分类

        String[] types = {
            "全部",
            "突击步枪",
            "狙击枪",
            "手枪",
            "刀具"
        };

        Spinner filter =
            new Spinner(this);

        ArrayAdapter<String> adapter =
            new ArrayAdapter<>(
                this,
                android.R.layout
                    .simple_spinner_dropdown_item,
                types
            );

        filter.setAdapter(adapter);

        root.addView(filter);

        // 武器列表

        ScrollView scroll =
            new ScrollView(this);

        LinearLayout list =
            new LinearLayout(this);

        list.setOrientation(
            LinearLayout.VERTICAL
        );

        scroll.addView(list);

        root.addView(
            scroll,
            new LinearLayout.LayoutParams(
                -1, 0, 1
            )
        );

        filter.setOnItemSelectedListener(

            new AdapterView.OnItemSelectedListener() {

                @Override
                public void onNothingSelected(
                    AdapterView<?> parent
                ) {
                }

                @Override
                public void onItemSelected(
                    AdapterView<?> parent,
                    View view,
                    int position,
                    long id
                ) {

                    list.removeAllViews();

                    for(int i = 0;
                        i < weapons.size();
                        i++) {

                        Weapon w = weapons.get(i);

                        if(position != 0 &&
                           w.type != SLOT_TYPES[position - 1]) {

                            continue;
                        }

                        addWeaponRow(
                            list,
                            i
                        );
                    }
                }
            }
        );

        addButton(
            root,
            "返回大厅",
            this::showMenu
        );

        setContentView(root);
    }

    // ==============================
    // 武器列表单行
    // ==============================

    void addWeaponRow(
        LinearLayout list,
        int index
    ) {

        Weapon w = weapons.get(index);

        LinearLayout row =
            new LinearLayout(this);

        row.setOrientation(
            LinearLayout.HORIZONTAL
        );

        row.setPadding(5, 6, 5, 6);

        row.setBackgroundColor(
            index % 2 == 0
                ? PANEL
                : BG
        );

        WeaponPreview preview =
            new WeaponPreview(this, w);

        row.addView(
            preview,
            new LinearLayout.LayoutParams(
                145, 85
            )
        );

        LinearLayout info =
            new LinearLayout(this);

        info.setOrientation(
            LinearLayout.VERTICAL
        );

        info.setPadding(8, 3, 3, 3);

        info.addView(
            createLabel(
                w.name,
                14,
                COLORS[w.grade]
            )
        );

        info.addView(
            createLabel(
                w.typeName() +
                "  |  " +
                GRADES[w.grade] +
                "级",
                12,
                Color.WHITE
            )
        );

        String status =
            w.unlocked()
                ? "已解锁"
                : "需要" +
                    RANKS[w.grade] +
                    "段位";

        info.addView(
            createLabel(
                status,
                12,
                w.unlocked()
                    ? 0xFF4BE28B
                    : 0xFFFF7777
            )
        );

        row.addView(
            info,
            new LinearLayout.LayoutParams(
                0, -1, 1
            )
        );

        row.setOnClickListener(v -> {

            showWeaponDetails(index);
        });

        list.addView(
            row,
            new LinearLayout.LayoutParams(
                -1, 100
            )
        );
    }

    // ==============================
    // 武器详情
    // ==============================

    void showWeaponDetails(int index) {

        if (index < 0 || index >= weapons.size()) {
            Toast.makeText(
                this,
                "武器数据不存在",
                Toast.LENGTH_SHORT
            ).show();
            return;
        }

        closeWeapon3DPreview();

        final Weapon w = weapons.get(index);

        // 页面采用横屏左右布局：左侧3D模型，右侧属性与操作。
        LinearLayout root = createPage();

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = createLabel(
            w.name + "  ·  " + QUALITY[w.grade],
            21,
            COLORS[w.grade]
        );
        title.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        header.addView(
            title,
            new LinearLayout.LayoutParams(0, 52, 1f)
        );

        Button back = createButton(
            "返回仓库",
            this::showWeapons
        );
        header.addView(
            back,
            new LinearLayout.LayoutParams(116, 48)
        );

        root.addView(
            header,
            new LinearLayout.LayoutParams(-1, 54)
        );

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);

        root.addView(
            body,
            new LinearLayout.LayoutParams(-1, 0, 1f)
        );

        // 直接调用项目已有的OpenGL ES 2.0武器预览组件。
        weapon3DView = new Weapon3DView(
            this,
            w.name,
            w.type,
            w.grade,
            w.style
        );
        weapon3DView.setContentDescription(
            w.name + " 三维武器模型。单指拖动旋转，双指捏合缩放。"
        );

        body.addView(
            weapon3DView,
            new LinearLayout.LayoutParams(0, -1, 1.55f)
        );

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(8, 6, 8, 6);
        side.setBackgroundColor(PANEL);

        body.addView(
            side,
            new LinearLayout.LayoutParams(0, -1, 1f)
        );

        String magazineText = w.type == KNIFE
            ? "无限"
            : String.valueOf(w.magazine);
        String intervalText = w.type == KNIFE
            ? "不适用"
            : w.interval + " ms";
        String reloadText = w.type == KNIFE
            ? "不适用"
            : w.reloadTime + " ms";

        String stats =
            "武器类型：" + w.typeName() +
            "\n品质：" + QUALITY[w.grade] +
            "\n评级：" + GRADES[w.grade] +
            "\n伤害：" + w.damage +
            "\n弹匣容量：" + magazineText +
            "\n射击间隔：" + intervalText +
            "\n换弹时间：" + reloadText +
            "\n射程参数：" + (int) w.range;

        TextView statsView = createLabel(
            stats,
            13,
            Color.WHITE
        );
        statsView.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        statsView.setPadding(8, 4, 4, 4);

        side.addView(
            statsView,
            new LinearLayout.LayoutParams(-1, 0, 1f)
        );

        TextView gestureHint = createLabel(
            "单指拖动：旋转模型\n双指捏合：缩放模型",
            11,
            0xFF9FC9E8
        );
        side.addView(
            gestureHint,
            new LinearLayout.LayoutParams(-1, 38)
        );

        Button inspect = createButton(
            "360° 检视",
            () -> {
                if (weapon3DView != null) {
                    weapon3DView.playInspectAnimation();
                }
            }
        );
        side.addView(
            inspect,
            new LinearLayout.LayoutParams(-1, 44)
        );
        addSpace(side, 4);

        Button fire = createButton(
            "开火展示",
            () -> {
                if (weapon3DView != null) {
                    weapon3DView.fireOnce();
                }
            }
        );
        side.addView(
            fire,
            new LinearLayout.LayoutParams(-1, 44)
        );
        addSpace(side, 4);

        Button reset = createButton(
            "重置视角",
            () -> {
                if (weapon3DView != null) {
                    weapon3DView.resetRotation();
                }
            }
        );
        side.addView(
            reset,
            new LinearLayout.LayoutParams(-1, 44)
        );
        addSpace(side, 4);

        if (w.unlocked()) {
            Button equip = createButton(
                "装备到背包",
                () -> {
                    if (equipWeapon(index)) {
                        closeWeapon3DPreview();
                        Toast.makeText(
                            this,
                            "已装备：" + w.name,
                            Toast.LENGTH_SHORT
                        ).show();
                        showWeapons();
                    }
                }
            );
            side.addView(
                equip,
                new LinearLayout.LayoutParams(-1, 48)
            );
        } else {
            TextView locked = createLabel(
                "尚未解锁\n达到" + RANKS[w.grade] + "段位后解锁",
                12,
                RED
            );
            side.addView(
                locked,
                new LinearLayout.LayoutParams(-1, 48)
            );
        }

        setContentView(root);
        immersive();
    }

    // ==============================
    // 战术背包
    // ==============================

    void showBackpack() {

        closeWeapon3DPreview();

        validateLoadout();

        LinearLayout root =
            createPage();

        root.addView(
            createLabel(
                "战术背包",
                29,
                CYAN
            )
        );

        root.addView(
            createLabel(
                "四个武器槽位 · 同时携带",
                14,
                Color.WHITE
            )
        );

        // 四个武器槽

        ScrollView scroll =
            new ScrollView(this);

        LinearLayout content =
            new LinearLayout(this);

        content.setOrientation(
            LinearLayout.VERTICAL
        );

        scroll.addView(content);

        root.addView(
            scroll,
            new LinearLayout.LayoutParams(
                -1, 0, 1
            )
        );

        for(int slot = 0;
            slot < 4;
            slot++) {

            final int currentSlot = slot;

            Weapon w =
                getSlotWeapon(slot);

            LinearLayout card =
                new LinearLayout(this);

            card.setOrientation(
                LinearLayout.VERTICAL
            );

            card.setPadding(
                10, 8, 10, 8
            );

            card.setBackgroundColor(
                PANEL
            );

            card.addView(
                createLabel(
                    (slot + 1) +
                    "号槽 · " +
                    SLOT_NAMES[slot],
                    19,
                    CYAN
                )
            );

            WeaponPreview preview =
                new WeaponPreview(this, w);

            card.addView(
                preview,
                new LinearLayout.LayoutParams(
                    -1, 125
                )
            );

            card.addView(
                createLabel(
                    w.name +
                    "\n评级：" +
                    GRADES[w.grade] +
                    "\n伤害：" +
                    w.damage,
                    14,
                    COLORS[w.grade]
                )
            );

            Button change =
                createButton(
                    "更换" + SLOT_NAMES[slot],
                    () -> showSlotWeapons(
                        currentSlot
                    )
                );

            card.addView(
                change,
                new LinearLayout.LayoutParams(
                    -1, 50
                )
            );

            content.addView(
                card,
                new LinearLayout.LayoutParams(
                    -1, -2
                )
            );

            addSpace(content, 8);
        }

        // 防具信息

        root.addView(
            createLabel(
                "当前防具：" +
                currentArmor().name,
                18,
                COLORS[armorIndex + 1]
            )
        );

        addButton(
            root,
            "更换防弹衣",
            this::showArmors
        );

        addButton(
            root,
            "返回大厅",
            this::showMenu
        );

        setContentView(root);
    }

    // ==============================
    // 单个槽位武器选择
    // ==============================

    void showSlotWeapons(int slot) {

        int type = SLOT_TYPES[slot];

        LinearLayout list =
            new LinearLayout(this);

        list.setOrientation(
            LinearLayout.VERTICAL
        );

        ScrollView scroll =
            new ScrollView(this);

        scroll.addView(list);

        for(int i = 0;
            i < weapons.size();
            i++) {

            Weapon w = weapons.get(i);

            if(w.type != type) {
                continue;
            }

            final int index = i;

            Button b =
                createButton(
                    w.name +
                    "  [" +
                    GRADES[w.grade] +
                    "]",
                    () -> {

                        if(!equipWeapon(index)) {

                            Toast.makeText(
                                this,
                                "尚未解锁该武器",
                                Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

                        showBackpack();
                    }
                );

            b.setEnabled(
                w.unlocked()
            );

            list.addView(
                b,
                new LinearLayout.LayoutParams(
                    -1, 52
                )
            );
        }

        new AlertDialog.Builder(this)

            .setTitle(
                "选择" + SLOT_NAMES[slot]
            )

            .setView(scroll)

            .setNegativeButton(
                "关闭",
                null
            )

            .show();
    }

    // ==============================
    // 防具选择界面
    // ==============================

    void showArmors() {

        closeWeapon3DPreview();

        LinearLayout root =
            createPage();

        root.addView(
            createLabel(
                "防具装备",
                29,
                CYAN
            )
        );

        root.addView(
            createLabel(
                "选择适合你的防护装备",
                14,
                Color.WHITE
            )
        );

        ScrollView scroll =
            new ScrollView(this);

        LinearLayout content =
            new LinearLayout(this);

        content.setOrientation(
            LinearLayout.VERTICAL
        );

        scroll.addView(content);

        root.addView(
            scroll,
            new LinearLayout.LayoutParams(
                -1, 0, 1
            )
        );

        for(int i = 0;
            i < armors.size();
            i++) {

            final int index = i;

            Armor armor = armors.get(i);

            LinearLayout card =
                new LinearLayout(this);

            card.setOrientation(
                LinearLayout.VERTICAL
            );

            card.setPadding(
                12, 10, 12, 10
            );

            card.setBackgroundColor(
                PANEL
            );

            card.addView(
                createLabel(
                    armor.name,
                    21,
                    armor.color
                )
            );

            // 防弹衣模型

            ArmorPreview preview =
                new ArmorPreview(
                    this,
                    armor,
                    armorIndex == i
                );

            card.addView(
                preview,
                new LinearLayout.LayoutParams(
                    -1, 160
                )
            );

            card.addView(
                createLabel(
                    "护甲值：" +
                    armor.durability +
                    "\n伤害减免：" +
                    (int)(
                        armor.reduction * 100
                    ) +
                    "%\n解锁段位：" +
                    RANKS[armor.unlockRank],
                    15,
                    Color.WHITE
                )
            );

            Button equip =
                createButton(
                    armorIndex == i
                        ? "当前装备"
                        : "装备防弹衣",
                    () -> {

                        if(!equipArmor(index)) {

                            Toast.makeText(
                                this,
                                "段位不足，无法解锁",
                                Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

                        Toast.makeText(
                            this,
                            "已装备" + armor.name,
                            Toast.LENGTH_SHORT
                        ).show();

                        showArmors();
                    }
                );

            equip.setEnabled(
                armor.unlocked()
            );

            card.addView(equip);

            content.addView(
                card,
                new LinearLayout.LayoutParams(
                    -1, -2
                )
            );

            addSpace(content, 10);
        }

        addButton(
            root,
            "返回大厅",
            this::showMenu
        );

        setContentView(root);
    }

    // ==============================
    // 防具预览
    // ==============================

    class ArmorPreview extends View {

        Armor armor;

        boolean selected;

        ArmorPreview(
            Context context,
            Armor armor,
            boolean selected
        ) {

            super(context);

            this.armor = armor;

            this.selected = selected;
        }

        @Override
        protected void onDraw(Canvas c) {

            super.onDraw(c);

            c.drawColor(0xFF172234);

            drawArmorModel(
                c,
                armor,
                new RectF(
                    0,
                    0,
                    getWidth(),
                    getHeight()
                ),
                selected
            );
        }
    }

    // ==============================
    // 快速装备信息
    // ==============================

    String backpackSummary() {

        StringBuilder s =
            new StringBuilder();

        for(int i = 0; i < 4; i++) {

            Weapon w =
                getSlotWeapon(i);

            s.append(
                SLOT_NAMES[i]
            );

            s.append("：");

            s.append(w.name);

            s.append("\n");
        }

        s.append(
            "防具：" +
            currentArmor().name
        );

        return s.toString();
    }

    // ==============================
    // 进入游戏
    // 后续第4段、第5段实现战斗引擎
    // ==============================

    void startGame(int mode) {

        closeWeapon3DPreview();

        if(game != null) {

            game.active = false;
        }

        selectedMode = mode;

        saveGame();

        game = new GameView(
            this,
            mode
        );

        setContentView(game);

        immersive();
    }
}

    // ==========================================
    // PART 3 END - QZKING V3.0
    // ==========================================
    
