package com.fantasy.snake.scene;

/** ظاهر محیط هر مرحله: رنگ زمین و آسمان، نور، تزئینات و مانع‌ها. رنگ‌ها RGB هستند. */
public final class Theme {
    /** طرح روی خانه‌ها (همان عدد در ground.frag). */
    public static final int PLAIN = 0, WAVES = 1, CRACKS = 2, SPECKLES = 3, RAINBOW = 4;

    public final int tileA, tileB, line, edgeA, edgeB;
    public final int fog, skyTop, horizon, hill, moon;
    public final float stars;
    public final int skyLight, groundLight, sun;
    public final int pattern;
    /** تزئینات کوچک و کوتاه داخل زمین (با مانع اشتباه نشوند). */
    public final MeshId[] decor;
    public final int decorTint;
    /** اجسام بلند روی خط مرز. */
    public final MeshId landmark;
    public final int landmarkTint;
    public final MeshId obstacle;
    public final int obstacleTint;

    private Theme(int[] ground, int[] sky, float stars, int[] light, int pattern, MeshId[] decor, int decorTint,
                  MeshId landmark, int landmarkTint, MeshId obstacle, int obstacleTint) {
        this.tileA = ground[0];
        this.tileB = ground[1];
        this.line = ground[2];
        this.edgeA = ground[3];
        this.edgeB = ground[4];
        this.fog = sky[0];
        this.skyTop = sky[1];
        this.horizon = sky[2];
        this.hill = sky[3];
        this.moon = sky[4];
        this.stars = stars;
        this.skyLight = light[0];
        this.groundLight = light[1];
        this.sun = light[2];
        this.pattern = pattern;
        this.decor = decor;
        this.decorTint = decorTint;
        this.landmark = landmark;
        this.landmarkTint = landmarkTint;
        this.obstacle = obstacle;
        this.obstacleTint = obstacleTint;
    }

    private static final int[] NIGHT = {0x8089B8, 0x472E66, 0xC7B89E};
    private static final int[] DAY = {0xB8C8E0, 0x6A6458, 0xD0C0A0};
    private static final int[] WARM = {0xB09898, 0x6A3A30, 0xE0B080};
    private static final int[] COOL = {0x7090A8, 0x203A50, 0xA8C0D0};

    private static final MeshId[] GARDEN = {MeshId.GRASS, MeshId.GRASS, MeshId.FLOWER, MeshId.MUSHROOM};
    private static final MeshId[] FLOWERS = {MeshId.FLOWER, MeshId.FLOWER, MeshId.GRASS};
    private static final MeshId[] STONES = {MeshId.PROP_ROCK};
    private static final MeshId[] DRY = {MeshId.PROP_ROCK, MeshId.GRASS};
    private static final MeshId[] FUNGI = {MeshId.MUSHROOM, MeshId.GRASS};
    private static final MeshId[] REEF = {MeshId.PROP_CORAL, MeshId.GRASS};

    private static final Theme[] ALL = {
            // 1 enchanted night
            new Theme(new int[]{0x160E30, 0x1D133E, 0x1A1433, 0x4DD9FF, 0xE666FF}, new int[]{0x2B144D, 0x090420, 0x752B80, 0x17092E, 0xFFF0D6}, 1f, NIGHT, PLAIN, GARDEN, 0x8FE0C0, MeshId.CRYSTAL, 0xFFFFFF, MeshId.OBSTACLE_ROCK, 0x8A7BB0),
            // 2 spring meadow
            new Theme(new int[]{0x3E8F3A, 0x47A043, 0x2E6E2C, 0xFFF27A, 0xFFFFFF}, new int[]{0xBFE3FF, 0x3C8DF0, 0xCDEBFF, 0x5FAE5A, 0xFFF6B0}, 0f, DAY, PLAIN, FLOWERS, 0xB8F070, MeshId.PROP_BLOSSOM, 0xFF9ECF, MeshId.OBSTACLE_ROCK, 0x9A9A9A),
            // 3 desert
            new Theme(new int[]{0xC9984C, 0xD4A457, 0xA97C3C, 0xFF7A3D, 0xFFD23F}, new int[]{0xF0C890, 0x4E7FD0, 0xFFD9A0, 0xC07A45, 0xFFF0C0}, 0f, WARM, WAVES, DRY, 0xC0A060, MeshId.PROP_CACTUS, 0x3E9E4A, MeshId.OBSTACLE_BLOCK, 0xB5713A),
            // 4 frozen lake
            new Theme(new int[]{0x7FBBD6, 0x8FC8E0, 0xE8FFFF, 0x2FA8FF, 0xFFFFFF}, new int[]{0xCFE9F7, 0x1E3F7A, 0xBFE6F5, 0x8FB6D6, 0xF0FAFF}, 0.3f, COOL, CRACKS, STONES, 0xEAF6FF, MeshId.PROP_SNOWMAN, 0xFFFFFF, MeshId.OBSTACLE_BLOCK, 0x4E8FE0),
            // 5 lava fields
            new Theme(new int[]{0x241210, 0x2E1812, 0xFF5A1E, 0xFF3D00, 0xFFB300}, new int[]{0x3A0E08, 0x120302, 0xA8300A, 0x240805, 0xFF7A40}, 0.2f, WARM, CRACKS, STONES, 0x70382A, MeshId.PROP_DEAD_TREE, 0x3A2420, MeshId.OBSTACLE_ROCK, 0xA0482A),
            // 6 deep ocean
            new Theme(new int[]{0x0A3A55, 0x0C4664, 0x1C6E8A, 0x40FFE0, 0x3F8CFF}, new int[]{0x0A4A66, 0x021428, 0x117A99, 0x063048, 0xBFFFF0}, 0.4f, COOL, WAVES, REEF, 0xFF9F70, MeshId.PROP_CORAL, 0xFF6F91, MeshId.OBSTACLE_ROCK, 0x3F8E9A),
            // 7 candy land
            new Theme(new int[]{0xE884B0, 0xF098C0, 0xFFFFFF, 0xFFFFFF, 0xFF4FA3}, new int[]{0xFFD6EA, 0x7FB8FF, 0xFFE3F2, 0xD98BE0, 0xFFFFFF}, 0f, DAY, SPECKLES, FLOWERS, 0xFFE066, MeshId.PROP_LOLLIPOP, 0xFF4F8B, MeshId.OBSTACLE_BLOCK, 0x8E5AE8),
            // 8 autumn forest
            new Theme(new int[]{0x6E421A, 0x7C4C20, 0x52300F, 0xFFB000, 0xFF5A1E}, new int[]{0xC98A55, 0x5A3A6E, 0xF2A65A, 0x6A3318, 0xFFE0B0}, 0.2f, WARM, PLAIN, GARDEN, 0xF0A030, MeshId.PROP_BLOSSOM, 0xE8701E, MeshId.OBSTACLE_ROCK, 0x8A7A6A),
            // 9 snowy mountain
            new Theme(new int[]{0xC4D4E8, 0xD2E0F0, 0xA8BCD8, 0x3F78E0, 0x9A6CF0}, new int[]{0xDCE8F8, 0x35507F, 0xE0ECFA, 0x8CA0C4, 0xFFFFFF}, 0.3f, COOL, SPECKLES, STONES, 0xF0F6FF, MeshId.PROP_PINE, 0x2E6B4E, MeshId.OBSTACLE_ROCK, 0x6F7E9A),
            // 10 jungle
            new Theme(new int[]{0x14401C, 0x1A4C22, 0x0E2E14, 0xB6FF3A, 0x2AFFC2}, new int[]{0x1E5030, 0x062418, 0x3F8A4A, 0x0B2A14, 0xE0FFB0}, 0.5f, NIGHT, PLAIN, GARDEN, 0x70D050, MeshId.PROP_PALM, 0x2F9E44, MeshId.OBSTACLE_ROCK, 0x8A8A5A),
            // 11 neon city
            new Theme(new int[]{0x0B0B14, 0x12121E, 0x0A5A70, 0xFF2BD6, 0x00E5FF}, new int[]{0x14102A, 0x02020A, 0x3A1670, 0x0A0A1C, 0xFF66CC}, 0.6f, NIGHT, PLAIN, STONES, 0x00E5FF, MeshId.PROP_PILLAR, 0x2BD6FF, MeshId.OBSTACLE_BLOCK, 0xD820B0),
            // 12 moon surface
            new Theme(new int[]{0x55555E, 0x606069, 0x42424A, 0xFFFFFF, 0x7FB2FF}, new int[]{0x101018, 0x000004, 0x202034, 0x34343C, 0x6FA8FF}, 2f, DAY, SPECKLES, STONES, 0x9A9AA4, MeshId.PROP_ROCK, 0xB0B0BC, MeshId.OBSTACLE_ROCK, 0xC8C0B0),
            // 13 sunset canyon
            new Theme(new int[]{0x8E3E22, 0x9A4828, 0x6C2C16, 0xFFD166, 0xFF6B35}, new int[]{0xD9703F, 0x3D1E5C, 0xFF9E5E, 0x6E2A1C, 0xFFE08A}, 0.2f, WARM, WAVES, DRY, 0xD09060, MeshId.PROP_PILLAR, 0xD9804E, MeshId.OBSTACLE_ROCK, 0xE09060),
            // 14 swamp
            new Theme(new int[]{0x2A361C, 0x324022, 0x1C2610, 0x9CFF57, 0xB0A0FF}, new int[]{0x3E4A30, 0x10140C, 0x5E6E3A, 0x1C2412, 0xD8FFB0}, 0.2f, NIGHT, WAVES, FUNGI, 0xA0C060, MeshId.PROP_DEAD_TREE, 0x6A5A40, MeshId.OBSTACLE_ROCK, 0x8A9060),
            // 15 crystal cave
            new Theme(new int[]{0x1A1030, 0x221440, 0x5B3FA0, 0x7FFFE0, 0xFF7FE0}, new int[]{0x1C0E36, 0x05020E, 0x3C1C66, 0x12082A, 0x9FF0FF}, 0.3f, NIGHT, CRACKS, FUNGI, 0xC0A0FF, MeshId.CRYSTAL, 0xFFFFFF, MeshId.OBSTACLE_BLOCK, 0x6E4FC0),
            // 16 cherry blossom
            new Theme(new int[]{0xA65A78, 0xB26684, 0xD898AE, 0xFFFFFF, 0xFF4F90}, new int[]{0xF4C6D8, 0x6A5AA8, 0xFFD9E6, 0x9A5A80, 0xFFF4F8}, 0.2f, DAY, SPECKLES, FLOWERS, 0xFFC8DC, MeshId.PROP_BLOSSOM, 0xFFB7CE, MeshId.OBSTACLE_ROCK, 0x6A5060),
            // 17 storm
            new Theme(new int[]{0x2A3038, 0x323844, 0x1A1E26, 0xFFF36B, 0x7FD4FF}, new int[]{0x3A4250, 0x0A0C12, 0x566072, 0x181C24, 0xC8D4E8}, 0f, COOL, WAVES, DRY, 0x708070, MeshId.PROP_DEAD_TREE, 0x3A3A38, MeshId.OBSTACLE_BLOCK, 0x8A94A0),
            // 18 golden temple
            new Theme(new int[]{0x7A5C18, 0x886A20, 0xD8B050, 0xFFE38A, 0xFF9A3C}, new int[]{0xB08838, 0x2A1A50, 0xFFC46B, 0x5A3E10, 0xFFF0C0}, 0.5f, WARM, PLAIN, STONES, 0xFFD35A, MeshId.PROP_PILLAR, 0xFFD35A, MeshId.OBSTACLE_BLOCK, 0xB03A2E),
            // 19 deep space
            new Theme(new int[]{0x07051A, 0x0C0926, 0x2A2466, 0x8C7BFF, 0xFF6BD6}, new int[]{0x08061C, 0x000008, 0x1A1040, 0x08061C, 0xFFB070}, 3f, NIGHT, SPECKLES, STONES, 0x8070C0, MeshId.CRYSTAL, 0xC080FF, MeshId.OBSTACLE_ROCK, 0x8B7AB0),
            // 20 rainbow finale
            new Theme(new int[]{0x34164E, 0x3E1C5C, 0xFFFFFF, 0xFF5A5A, 0x5AFF9A}, new int[]{0x4A2070, 0x12063A, 0xFF7AB8, 0x2A1048, 0xFFF6D0}, 1.5f, NIGHT, RAINBOW, FLOWERS, 0xFFE066, MeshId.PROP_LOLLIPOP, 0x40E0FF, MeshId.OBSTACLE_BLOCK, 0xFFC21F),
    };

    public static Theme of(int stage) {
        return ALL[Math.max(1, Math.min(ALL.length, stage)) - 1];
    }
}
