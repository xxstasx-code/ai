package com.aiworkshop;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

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
            "...ogg.ogg.ogg..", "................", "................", "................"}),
        new Shape("doubleaxe", "Секира", "Два лезвия, рубит с двух сторон", "секир|двусторонн", "damage", "axe", 8f, -3.1f, 0.0f, true, new String[] {"................", ".......oooo.....", "......obbbbo....", "......obaaaao...", ".......obaaaho..", "....o...oaaho...", "...obo...ohao...", "...obbo..hgoao..", "...obaaohg..oo..", "...oaaahg.......", "....oaahaao.....", ".....hgoooo.....", "....hg..........", "...hg...........", "..hg............", ".hg............."}),
        new Shape("mace", "Булава", "Тяжёлая шипастая головка", "булав", "knockback", "", 7f, -3.0f, 0.0f, true, new String[] {"................", "..........o..o..", ".........obooao.", "..........obaao.", ".........obbaaao", "........oobaaco.", ".........oacaaao", "........hgooao..", ".......hg...o...", "......hg........", ".....hg.........", "....hg..........", "...hg...........", "..hg............", ".cg.............", "................"}),
        new Shape("hoe", "Мотыга", "Рыхлит землю", "мотыг", "mining", "hoe", 1f, -1.0f, 0.0f, true, new String[] {"................", "..........oooo..", "........oobbbbo.", ".......obaaahao.", ".......ooo.hgo..", "..........hg....", ".........hg.....", "........hg......", ".......hg.......", "......hg........", ".....hg.........", "....hg..........", "...hg...........", "..hg............", ".hg.............", "................"})
    };

    static boolean known(String id) {
        for (Shape s : ALL) if (s.id().equals(id)) return true;
        return false;
    }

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

    /** 256 пикселей ARGB, 0 - прозрачный. Свои вещи рисует ИИ, обычные формы берутся готовыми. */
    static int[] paint(Shape shape, boolean custom, int[] colors, JsonObject spec) {
        int[] own = pixels(spec);
        if (own == null && custom) own = figures(spec);
        if (own != null) return own;
        int[] out = new int[256];
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int rgb = switch (shape.rows()[y].charAt(x)) {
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

    /** Картинка по пикселям: '.' пусто, буквы a, b, c... - цвета по порядку. Неровные строки не помеха. */
    private static int[] pixels(JsonObject spec) {
        if (!spec.has("pixels") || !spec.get("pixels").isJsonArray()) return null;
        List<Integer> palette = new ArrayList<>();
        if (spec.has("colors") && spec.get("colors").isJsonArray())
            for (JsonElement e : spec.getAsJsonArray("colors"))
                if (e.isJsonPrimitive()) palette.add(hex(e.getAsString(), 0x808080));
        JsonArray rows = spec.getAsJsonArray("pixels");
        int[] out = new int[256];
        int filled = 0;
        for (int y = 0; y < 16 && y < rows.size(); y++) {
            if (!rows.get(y).isJsonPrimitive()) continue;
            String row = rows.get(y).getAsString();
            for (int x = 0; x < 16 && x < row.length(); x++) {
                int index = Character.toLowerCase(row.charAt(x)) - 'a';
                if (index < 0 || index >= palette.size()) continue;
                out[y * 16 + x] = 0xFF000000 | palette.get(index);
                filled++;
            }
        }
        return filled >= 12 ? out : null;
    }

    /** Картинка из линий, прямоугольников и кругов: так рисуют и слабые модели. */
    private static int[] figures(JsonObject spec) {
        if (!spec.has("draw") || !spec.get("draw").isJsonArray()) return null;
        int[] out = new int[256];
        for (JsonElement e : spec.getAsJsonArray("draw")) {
            try {
                JsonObject f = e.getAsJsonObject();
                int color = 0xFF000000 | hex(f.get("color").getAsString(), 0x808080);
                JsonArray from = f.getAsJsonArray("from");
                JsonArray to = f.has("to") && f.get("to").isJsonArray() ? f.getAsJsonArray("to") : from;
                int x0 = coordinate(from, 0), y0 = coordinate(from, 1), x1 = coordinate(to, 0), y1 = coordinate(to, 1);
                int r = f.has("r") ? Math.max(0, Math.min(8, f.get("r").getAsInt())) : 1;
                String type = f.get("type").getAsString();
                if (type.equals("rect") && (Math.abs(x1 - x0) + 1) * (Math.abs(y1 - y0) + 1) > 150
                        || type.equals("circle") && r > 7) continue; // это фон, а не деталь
                if (type.equals("rect")) {
                    for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) dot(out, x, y, color);
                } else if (type.equals("circle")) {
                    for (int y = -r; y <= r; y++)
                        for (int x = -r; x <= r; x++) if (x * x + y * y <= r * r + r) dot(out, x0 + x, y0 + y, color);
                } else {
                    int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
                    for (int i = 0; i <= steps; i++) {
                        float t = steps == 0 ? 0 : (float) i / steps;
                        int x = Math.round(x0 + (x1 - x0) * t), y = Math.round(y0 + (y1 - y0) * t);
                        dot(out, x, y, color);
                        if (r > 1) dot(out, x + 1, y, color); // толстая линия
                    }
                }
            } catch (Exception ignored) { } // пропускаем кривую фигуру
        }
        int filled = 0;
        for (int p : out) if (p != 0) filled++;
        return filled >= 8 ? outline(out) : null;
    }

    private static int coordinate(JsonArray point, int i) {
        return Math.max(-8, Math.min(23, point.get(i).getAsInt()));
    }

    private static void dot(int[] out, int x, int y, int color) {
        if (x >= 0 && x < 16 && y >= 0 && y < 16) out[y * 16 + x] = color;
    }

    /** Тёмный контур, как у обычных предметов Minecraft. */
    private static int[] outline(int[] in) {
        int[] out = in.clone();
        for (int i = 0; i < 256; i++) {
            if (in[i] != 0) continue;
            int x = i % 16, y = i / 16;
            int near = x > 0 && in[i - 1] != 0 ? in[i - 1] : x < 15 && in[i + 1] != 0 ? in[i + 1]
                    : y > 0 && in[i - 16] != 0 ? in[i - 16] : y < 15 && in[i + 16] != 0 ? in[i + 16] : 0;
            if (near != 0) out[i] = 0xFF000000 | mix(near & 0xFFFFFF, 0, 0.6f);
        }
        return out;
    }

    private static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            result |= (int) (((a >> shift) & 255) * (1 - t) + ((b >> shift) & 255) * t) << shift;
        return result;
    }
}
