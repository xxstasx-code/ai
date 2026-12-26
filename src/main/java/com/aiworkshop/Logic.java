package com.aiworkshop;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

/** Разбор сетки крафта: из чего сложено, что за форма и что из этого логично получится. */
final class Logic {
    /** Часть id предмета, материал, "из чего", цвет, сила, особое свойство. */
    record Mat(String key, String name, String from, String color, float power, String ability) { }

    record Analysis(List<String> shapes, String hint, String why, String from, String color, String accent,
                    float tier, Set<String> abilities, Map<String, Integer> specials, boolean magic) { }

    private static final Mat[] MATERIALS = {
        m("netherite", "незерит", "из незерита", "5A4A4E", 1.3f, ""), m("diamond", "алмаз", "из алмаза", "4AEDD9", 1.15f, ""),
        m("emerald", "изумруд", "из изумруда", "17C55A", 1f, "luck"), m("gold", "золото", "из золота", "F9D849", .75f, "attack_speed"),
        m("iron", "железо", "из железа", "D8D8D8", 1f, ""), m("copper", "медь", "из меди", "E77C56", .85f, "lightning"),
        m("redstone", "редстоун", "из редстоуна", "D11F1F", 1f, "attack_speed"), m("lapis", "лазурит", "из лазурита", "2B50C8", .9f, "luck"),
        m("amethyst", "аметист", "из аметиста", "A06CD5", .9f, "reach"), m("quartz", "кварц", "из кварца", "EDE6DC", 1f, ""),
        m("obsidian", "обсидиан", "из обсидиана", "3B2754", 1.1f, "armor"), m("blaze", "огненный стержень", "из пламени", "FF8C1A", 1f, "fire"),
        m("magma", "магма", "из магмы", "D9480F", 1f, "fire"), m("lava", "лава", "из лавы", "FF6A00", 1f, "fire"),
        m("fire_charge", "огненный шар", "из огня", "FF6A00", 1f, "fireball"), m("gunpowder", "порох", "из пороха", "6B6B6B", .8f, "explosion"),
        m("tnt", "динамит", "из динамита", "C0392B", .8f, "explosion"), m("ender", "жемчуг Края", "из Края", "1E8C7A", 1f, "teleport"),
        m("slime", "слизь", "из слизи", "6BCB4A", .7f, "jump"), m("sugar", "сахар", "из сахара", "F5F5F5", .6f, "speed"),
        m("apple", "яблоко", "из яблока", "E23D3D", .6f, "heal"), m("ghast", "слеза гаста", "из слезы гаста", "CFE8F0", .8f, "heal"),
        m("feather", "перо", "из перьев", "F0F0F0", .6f, "slow_falling"), m("phantom", "мембрана фантома", "из мембраны", "B7C4E0", .7f, "slow_falling"),
        m("spider", "паучий глаз", "из паучьего глаза", "8A2440", .7f, "poison"), m("glow", "светопыль", "из светопыли", "FFD65A", .8f, "night_vision"),
        m("prismarine", "призмарин", "из призмарина", "5BA89A", .9f, "water_breathing"), m("ice", "лёд", "из льда", "9BD4FF", .8f, "slow"),
        m("snow", "снег", "из снега", "EFFBFF", .5f, "slow"), m("bone", "кость", "из кости", "E8E4D0", .7f, "knockback"),
        m("flint", "кремень", "из кремня", "4A4A4A", .8f, ""), m("coal", "уголь", "из угля", "333333", .6f, ""),
        m("leather", "кожа", "из кожи", "A0622D", .7f, ""), m("string", "нить", "из нити", "E8E8E8", .5f, ""),
        m("wool", "шерсть", "из шерсти", "DDDDDD", .5f, ""), m("glass", "стекло", "из стекла", "CFE9F2", .6f, ""),
        m("paper", "бумага", "из бумаги", "F2EEDC", .4f, ""), m("wheat", "пшеница", "из пшеницы", "D9B44A", .5f, ""),
        m("brick", "кирпич", "из кирпича", "B5523B", .9f, ""), m("stone", "камень", "из камня", "8A8A8A", .8f, "knockback"),
        m("stick", "палка", "из дерева", "9C6B30", .6f, ""), m("plank", "доски", "из дерева", "B8945F", .6f, ""),
        m("log", "бревно", "из дерева", "6B5030", .6f, ""), m("wood", "дерево", "из дерева", "9C6B30", .6f, "")
    };
    private static final Set<String> MAGIC = Set.of("fire", "fireball", "explosion", "teleport", "jump", "speed", "heal",
            "slow_falling", "poison", "night_vision", "water_breathing", "slow", "lightning");
    private static final Set<String> HANDLES = Set.of("stick", "bone", "blaze_rod", "end_rod", "bamboo");

    private static Mat m(String key, String name, String from, String color, float power, String ability) {
        return new Mat(key, name, from, color, power, ability);
    }

    static String path(ItemStack s) {
        String id = s.getItem() instanceof PartItem ? PartItem.source(s) // осколки считаются своим материалом
                : String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem()));
        return id.substring(id.indexOf(':') + 1);
    }

    private static boolean matches(String path, String key) {
        if (key.contains("_")) return path.contains(key);
        for (String part : path.split("_"))
            if (part.startsWith(key) || key.equals("stone") && part.endsWith(key)) return true;
        return false;
    }

    static Mat material(String path) {
        for (Mat mat : MATERIALS) if (matches(path, mat.key())) return mat;
        String color = String.format("%06X", 0x808080 | (path.hashCode() & 0x7F7F7F));
        return m(path, path.replace('_', ' '), "из " + path.replace('_', ' '), color, .8f, "");
    }

    static Analysis analyze(List<ItemStack> grid) {
        char[] cells = new char[9];
        Map<String, Character> letters = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Integer> specials = new LinkedHashMap<>();
        StringBuilder drawing = new StringBuilder();
        int head = 0, handles = 0;
        boolean string = false;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = i < grid.size() ? grid.get(i) : ItemStack.EMPTY;
            if (stack.isEmpty()) {
                cells[i] = '.';
                drawing.append('.');
            } else {
                String path = path(stack);
                boolean handle = HANDLES.contains(path);
                cells[i] = handle ? 'H' : 'M';
                if (handle) handles++;
                else head++;
                string |= path.equals("string");
                counts.merge(path, 1, Integer::sum);
                drawing.append((char) letters.computeIfAbsent(path, k -> (char) ('A' + letters.size())));
                boolean first = true;
                for (Mat mat : MATERIALS)
                    if (matches(path, mat.key())) {
                        if (!mat.ability().isEmpty() && (first || !mat.key().equals("stone")))
                            specials.merge(mat.ability(), 1, Integer::sum);
                        first = false;
                    }
            }
            if (i % 3 == 2) drawing.append('\n');
        }
        specials.replaceAll((k, v) -> Math.min(5, v));

        // главный материал - самый частый из тех, что не рукоять
        String main = counts.keySet().stream().filter(p -> !HANDLES.contains(p))
                .max(Comparator.comparing(counts::get)).orElse("stick");
        Mat mat = material(main);
        float tier = (float) counts.keySet().stream().filter(p -> !HANDLES.contains(p))
                .mapToDouble(p -> material(p).power()).max().orElse(.6);

        String pattern = pattern(cells);
        String[] found = shapes(pattern, head, handles, string);
        List<String> shapes = List.of(found[0].split(" "));

        Set<String> abilities = new LinkedHashSet<>(List.of("damage", "knockback", "reach", "attack_speed", "mining"));
        abilities.addAll(specials.keySet());
        if (specials.containsKey("fire")) abilities.add("fireball");
        if (shapes.contains("hammer") && head >= 4) abilities.add("area");
        String accent = "FFF3C4";
        boolean magic = false;
        for (String path : counts.keySet()) {
            Mat special = material(path);
            if (MAGIC.contains(special.ability())) {
                magic = true;
                accent = special.color();
            }
        }

        StringBuilder legend = new StringBuilder();
        letters.forEach((path, letter) -> legend.append(letter).append(" - ").append(material(path).name())
                .append(" (").append(path).append(") x").append(counts.get(path)).append("; "));
        String hint = "Сетка 3x3 ('.' пусто):\n" + drawing + "где " + legend + "\nРазбор: " + found[1]
                + ".\nЛогичные формы (shape): " + String.join(", ", shapes) + ".\nГлавный материал: " + mat.name()
                + ".\nРазрешённые abilities: " + String.join(", ", abilities) + ".\n"
                + (magic ? "Есть особые ингредиенты: дай особое действие, подходящее к ним."
                : "Особых ингредиентов нет: никакой магии, только прочность, урон и удобство.");
        return new Analysis(shapes, hint, found[1], mat.from(), mat.color(), accent, tier, abilities, specials, magic);
    }

    /** Занятые ячейки без пустых краёв, строки через "/": H - рукоять, M - материал. */
    private static String pattern(char[] cells) {
        int top = 3, bottom = -1, left = 3, right = -1;
        for (int i = 0; i < 9; i++)
            if (cells[i] != '.') {
                top = Math.min(top, i / 3);
                bottom = Math.max(bottom, i / 3);
                left = Math.min(left, i % 3);
                right = Math.max(right, i % 3);
            }
        StringBuilder out = new StringBuilder();
        for (int row = top; row <= bottom; row++) {
            if (row > top) out.append('/');
            for (int col = left; col <= right; col++) out.append(cells[row * 3 + col]);
        }
        return out.toString();
    }

    /** {формы через пробел, объяснение}. */
    private static String[] shapes(String pattern, int head, int handles, boolean string) {
        if (string && handles > 0) return new String[] {"bow staff wand", "палки и нить - натянутый лук или что-то похожее"};
        switch (pattern) {
            case "H/H/H": return new String[] {"spear stick stakes", "три палки столбиком - длинное древко: копьё, длинная палка или колья"};
            case "H/H": return new String[] {"stick spear wand", "две палки столбиком - древко"};
            case "H": return new String[] {"stick wand stakes", "одна палка - жезл или кол"};
            case "M/M/H": return new String[] {"sword dagger spear", "клинок из двух частей на рукояти - меч"};
            case "M/H": return new String[] {"dagger wand shovel", "короткое лезвие на рукояти - кинжал"};
            case "M/H/H": return new String[] {"shovel spear mace", "одна головка на длинной рукояти - лопата или копьё"};
            case "MMM/.H./.H.": return new String[] {"pickaxe hammer doubleaxe", "широкая головка на рукояти - кирка"};
            case "MM/MH/.H", "MM/HM/H.": return new String[] {"axe doubleaxe hammer", "головка сбоку от рукояти - топор"};
            case "MM/.H/.H", "MM/H./H.": return new String[] {"hoe scythe axe", "узкая головка под углом - мотыга или коса"};
            case "MMM/MHM/.H.", "MMM/MMM/.H.": return new String[] {"hammer doubleaxe mace", "массивная головка вокруг рукояти - тяжёлое оружие: молот, секира или булава"};
            case "MM/MM/.H", "MM/MM/H.": return new String[] {"hammer mace axe", "квадратная головка на рукояти - молот"};
            case ".M./MMM/.H.", ".M./MHM/.H.": return new String[] {"mace hammer staff", "головка крестом на рукояти - булава"};
            case "M.M/.M./.H.", "M.M/MHM/.H.", "M.M/MMM/.H.": return new String[] {"spear staff doubleaxe", "зубцы на древке - трезубец или посох"};
            default: break;
        }
        if (handles > 0 && head >= 4) return new String[] {"hammer doubleaxe mace", "много материала на рукояти - тяжёлое оружие"};
        if (handles > 0 && head > 0) return new String[] {"sword axe spear", "материал на рукояти - оружие или инструмент"};
        if (handles > 0) return new String[] {"spear stick stakes", "только палки - древки и колья"};
        if (head >= 4) return new String[] {"orb gem ring", "плотный набор материала без рукояти - сгусток, камень или кольцо"};
        return new String[] {"gem ring orb", "один-два материала без рукояти - камень, кольцо или сфера"};
    }
}
