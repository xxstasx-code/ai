package com.aiworkshop;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Формы предметов и рисование их текстур 16x16. */
final class Sprites {
    record Shape(String id, String noun, String about, String words, String ability, String tool,
                 float damage, float speed, float reach, boolean single, String[] rows) { }

    static final Shape[] ALL = {
        new Shape("sword", "Меч", "Надёжный клинок", " меч|клинок", "damage", "sword", 6f, -2.4f, 0f, true, new String[] {
            ".............ooo", "............obbo", "...........obaao", "..........obaao.",
            ".........obaao..", "........obaao...", ".......obaao....", "..oo..obaao.....",
            "..occobaao......", "...occaao.......", "....ocao........", "...ghocco.......",
            "..ghg.occo......", ".ccg...oo.......", "ccc.............", ".c.............."}),
        new Shape("dagger", "Кинжал", "Быстрые удары", "кинжал| нож ", "attack_speed", "sword", 3f, -1.4f, 0f, true, new String[] {
            "................", "................", "................", "...........ooo..",
            "..........obbo..", ".........obaao..", "........obaao...", ".......obaao....",
            "....oo.baao.....", "....occaao......", ".....occo.......", "....ghocco......",
            "...ghg..oo......", "..ccg...........", "..cc............", "................"}),
        new Shape("spear", "Копьё", "Достаёт дальше обычного оружия", " копь", "reach", "", 5f, -2.7f, 1.5f, true, new String[] {
            "...........ooooo", "...........obbbo", "............oabo", "...........obaao",
            "..........ccaoao", ".........chcc.o.", ".........hg.....", "........hg......",
            ".......hg.......", "......hg........", ".....hg.........", "....hg..........",
            "...hg...........", "..hg............", ".hg.............", "hg.............."}),
        new Shape("axe", "Топор", "Рубит и крушит", "топор", "mining", "axe", 7f, -3.0f, 0f, true, new String[] {
            "................", "........oooo....", ".......obbbao...", "......obaaaao...",
            "......obaahhao..", ".......oohgaaao.", "........hg.oaao.", ".......hg...oo..",
            "......hg........", ".....hg.........", "....hg..........", "...hg...........",
            "..hg............", ".hg.............", ".g..............", "................"}),
        new Shape("hammer", "Молот", "Тяжёлые удары", "молот|кувалд", "knockback", "pickaxe", 8f, -3.2f, 0f, true, new String[] {
            ".........oo.....", "........obbo....", ".......obbaao...", "......obaaaaao..",
            ".....obaaaaaaao.", "......oaaccaaaao", ".......oaccaaao.", "........ohaaao..",
            ".......hg.oao...", "......hg...o....", ".....hg.........", "....hg..........",
            "...hg...........", "..hg............", ".cg.............", "................"}),
        new Shape("pickaxe", "Кирка", "Добывает камень и руду", "кирк", "mining", "pickaxe", 3f, -2.8f, 0f, true, new String[] {
            "................", ".....ooooooo....", "....obbbbbbbao..", ".....ooooaaahao.",
            ".........ooahgo.", "..........hgaao.", ".........hg.oao.", "........hg..oao.",
            ".......hg...oao.", "......hg....obo.", ".....hg......o..", "....hg..........",
            "...hg...........", "..hg............", ".hg.............", "................"}),
        new Shape("shovel", "Лопата", "Копает землю и песок", "лопат", "mining", "shovel", 2.5f, -3.0f, 0f, true, new String[] {
            "................", "..........oooo..", ".........obbbbo.", "........obaaaao.",
            "........obaaaao.", ".........oaaaao.", "........hgoaao..", ".......hg..oo...",
            "......hg........", ".....hg.........", "....hg..........", "...hg...........",
            ".gghg...........", ".ghg............", "..g.............", "................"}),
        new Shape("scythe", "Коса", "Широкий замах", " коса | косу ", "damage", "hoe", 4f, -2.6f, 0f, true, new String[] {
            "................", "......oooooooo..", "....oobbbbbbaho.", "...obaaaaaaahgo.",
            "..obaaooooohgao.", "..oao.....hg.o..", ".oo......hg.....", "........hg......",
            ".......hg.......", "......hg........", ".....hg.........", "....hg..........",
            "...hg...........", "..hg............", ".hg.............", "................"}),
        new Shape("staff", "Посох", "Хранит силу", "посох", "heal", "", 3f, -2.4f, 0f, true, new String[] {
            "................", "..........oooo..", ".........obbaao.", "........obcccbao",
            "........oacccaao", ".........oaccao.", "........hgoaao..", ".......hg..oo...",
            "......hg........", ".....hg.........", "....hg..........", "...hg...........",
            "..hg............", ".hg.............", "hg..............", "................"}),
        new Shape("wand", "Жезл", "Выпускает силу по ПКМ", "жезл|палочк", "fireball", "", 1f, -2.0f, 0f, true, new String[] {
            "................", "............c...", "..........c.b.c.", "...........bcb..",
            "..........cbaab.", "...........bab..", "..........c.a.c.", ".........hg.....",
            "........hg......", ".......hg.......", "......hg........", ".....hg.........",
            "....ac..........", "...cg...........", "................", "................"}),
        new Shape("bow", "Лук", "Изогнутый лук", " лук ", "damage", "", 2f, -2.0f, 0f, true, new String[] {
            "................", "....ooooo.......", "...ohhhhhoo.....", "...ogggggghoo...",
            ".....c....gghho.", "......c.....gho.", ".......c.....gho", "........c....gho",
            ".........c....ho", "..........c..gho", "...........c.gho", "............cgho",
            ".............cho", "..............oo", "................", "................"}),
        new Shape("orb", "Сфера", "Сгусток силы", "сфер| орб", "heal", "", 0f, 0f, 0f, false, new String[] {
            "................", "................", ".....oooooo.....", "....obbbbaao....",
            "...obbbaaaaao...", "..obbaaaaccaao..", "..obaaaaccccao..", "..obaaaaccccao..",
            "..oaaaaaaccaao..", "..oaaaaaaaaaao..", "...oaaaaaaaao...", "....oaaaaaao....",
            ".....oooooo.....", "................", "................", "................"}),
        new Shape("gem", "Самоцвет", "Камень с характером", "самоцвет|кристалл", "luck", "", 0f, 0f, 0f, false, new String[] {
            "................", "................", "................", "....oooooooo....",
            "...obbbbaaaao...", "..obbccaaaaaao..", ".oooooooooooooo.", "..obbbaaaaaaao..",
            "...obbaaaaaao...", "....obaaaaao....", ".....obaaao.....", "......obao......",
            ".......oo.......", "................", "................", "................"}),
        new Shape("ring", "Кольцо", "Помогает, пока в руке", "кольц", "move_speed", "", 0f, 0f, 0f, false, new String[] {
            "................", "................", ".......oo.......", "......obco......",
            ".....ooccoo.....", "....obaooaao....", "...oba....oao...", "...oa......ao...",
            "...oa......ao...", "...oa......ao...", "....oa....ao....", ".....oaaaao.....",
            "......oooo......", "................", "................", "................"}),
        new Shape("potion", "Эликсир", "Пузырёк с силой", " зель|эликсир|бутыл", "heal", "", 0f, 0f, 0f, false, new String[] {
            "................", "......gggg......", "......ghhg......", ".......oo.......",
            "......o..o......", "......o..o......", ".....o....o.....", "....obbaaaao....",
            "...obbaaaaaao...", "...obaaccaaao...", "...oaaaccaaao...", "...oaaaaaaaao...",
            "....oaaaaaao....", ".....oooooo.....", "................", "................"}),
        new Shape("stick", "Длинная палка", "Держит врагов на расстоянии", " палк", "knockback", "", 2f, -2.0f, 1f, false, new String[] {
            "..............oo", ".............ohg", "............ohg.", "...........ohg..",
            "..........ohg...", ".........ocg....", "........ohg.....", ".......ohg......",
            "......ohg.......", ".....ohg........", "....ocg.........", "...ohg..........",
            "..ohg...........", ".ohg............", "ohg.............", "gg.............."}),
        new Shape("stakes", "Колья", "Связка заострённых кольев", "колья|кольев| кол ", "damage", "", 3f, -2.0f, 0f, false, new String[] {
            "................", "....b.......b...", "...ohg..b..ohg..", "...ohg.ohg.ohg..",
            "...ohg.ohg.ohg..", "...ohg.ohg.ohg..", "...ohg.ohg.ohg..", "..cccccccccccc..",
            "...ohg.ohg.ohg..", "...ohg.ohg.ohg..", "...ohg.ohg.ohg..", "...ohg.ohg.ohg..",
            "...ogg.ogg.ogg..", "................", "................", "................"})
    };

    static Shape shape(String id) {
        for (Shape s : ALL) if (s.id().equals(id)) return s;
        return shape("gem");
    }

    static int hex(String text, int fallback) {
        try { return Integer.parseInt(text.replace("#", "").trim(), 16) & 0xFFFFFF; }
        catch (Exception e) { return fallback; }
    }

    /** Три цвета: основной, рукоять, акцент. */
    static int[] colors(JsonObject spec) {
        int[] out = {0xB0B0B0, 0x8B5A2B, 0xFFD65A};
        if (spec.has("colors") && spec.get("colors").isJsonArray()) {
            JsonArray a = spec.getAsJsonArray("colors");
            for (int i = 0; i < 3 && i < a.size(); i++)
                if (a.get(i).isJsonPrimitive()) out[i] = hex(a.get(i).getAsString(), out[i]);
        }
        return out;
    }

    /** 256 пикселей ARGB, 0 - прозрачный. */
    static int[] paint(Shape shape, int[] colors, JsonObject spec) {
        String[] rows = custom(spec);
        if (rows == null) rows = shape.rows();
        int[] out = new int[256];
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int rgb = switch (rows[y].charAt(x)) {
                    case 'a' -> colors[0];
                    case 'b' -> mix(colors[0], 0xFFFFFF, 0.45f);
                    case 'o' -> mix(colors[0], 0, 0.55f);
                    case 'h' -> colors[1];
                    case 'g' -> mix(colors[1], 0, 0.45f);
                    case 'c' -> colors[2];
                    default -> -1;
                };
                if (rgb >= 0) out[y * 16 + x] = 0xFF000000 | rgb;
            }
        return out;
    }

    /** Своя картинка от ИИ, если она годится. */
    private static String[] custom(JsonObject spec) {
        if (!spec.has("pixels") || !spec.get("pixels").isJsonArray()) return null;
        JsonArray a = spec.getAsJsonArray("pixels");
        if (a.size() != 16) return null;
        String[] rows = new String[16];
        int filled = 0;
        for (int i = 0; i < 16; i++) {
            if (!a.get(i).isJsonPrimitive()) return null;
            rows[i] = a.get(i).getAsString();
            if (rows[i].length() != 16) return null;
            for (char c : rows[i].toCharArray()) if ("obahgc".indexOf(c) >= 0) filled++;
        }
        return filled >= 12 ? rows : null;
    }

    private static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            result |= (int) (((a >> shift) & 255) * (1 - t) + ((b >> shift) & 255) * t) << shift;
        return result;
    }
}
