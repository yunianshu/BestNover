package com.example.novel.enums;

/**
 * 仙侠修真境界天梯(对标《仙逆》DNA)。顺序即 rank,默认只能沿天梯单向前进;
 * "跌境/夺舍"等剧情性倒退必须先在伏笔台账登记,由 ChapterCommitService 放行。
 *
 * 12 阶:凝气→筑基→结丹→元婴→化神→婴变→问鼎→窥涅→净涅→碎涅→天尊→踏天。
 */
public enum CultivationRealm {
    凝气, 筑基, 结丹, 元婴, 化神, 婴变, 问鼎, 窥涅, 净涅, 碎涅, 天尊, 踏天;

    /** 解析境界名(容忍"凝气期/凝气境/凝气三层/初期凝气"等前后缀)。不在天梯上返回 null。 */
    public static CultivationRealm parse(String s) {
        if (s == null) return null;
        String t = s.trim();
        for (CultivationRealm r : values()) {
            if (t.contains(r.name())) return r;
        }
        return null;
    }

    public int rank() { return ordinal(); }

    /** 变迁分类:same/单阶前进=LEGAL;倒退=REGRESSION;跳级>1=JUMP;无境界信息=NA。 */
    public static Change classify(String from, String to) {
        CultivationRealm a = parse(from), b = parse(to);
        if (b == null) return Change.NA;
        if (a == null) return Change.LEGAL; // 首次记录该角色境界
        int d = b.rank() - a.rank();
        if (d < 0) return Change.REGRESSION;
        if (d > 1) return Change.JUMP;
        return Change.LEGAL;
    }

    public enum Change { LEGAL, REGRESSION, JUMP, NA }
}
