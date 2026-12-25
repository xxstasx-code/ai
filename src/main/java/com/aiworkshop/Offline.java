package com.aiworkshop;

import com.google.gson.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

/** Встроенный генератор: работает без нейросети и дополняет её ответы по словам игрока. */
final class Offline {
    /** Часть названия предмета, материал, цвет, свойство. */
    private static final String[][] MATERIALS = {
        {"netherite", "из незерита", "5A4A4E", "damage"}, {"diamond", "из алмаза", "4AEDD9", "damage"},
        {"emerald", "из изумруда", "17C55A", "luck"}, {"gold", "из золота", "F9D849", "attack_speed"},
        {"iron", "из железа", "D8D8D8", "damage"}, {"copper", "из меди", "E77C56", "lightning"},
        {"redstone", "из редстоуна", "D11F1F", "attack_speed"}, {"lapis", "из лазурита", "2B50C8", "luck"},
        {"amethyst", "из аметиста", "A06CD5", "reach"}, {"quartz", "из кварца", "EDE6DC", "damage"},
        {"obsidian", "из обсидиана", "3B2754", "armor"}, {"blaze", "из пламени", "FF8C1A", "fire"},
        {"magma", "из магмы", "D9480F", "fire"}, {"lava", "из лавы", "FF6A00", "fire"},
        {"fire_charge", "из огня", "FF6A00", "fireball"}, {"gunpowder", "из пороха", "6B6B6B", "explosion"},
        {"tnt", "из динамита", "C0392B", "explosion"}, {"ender", "из Края", "1E8C7A", "teleport"},
        {"slime", "из слизи", "6BCB4A", "jump"}, {"sugar", "из сахара", "F5F5F5", "speed"},
        {"apple", "из яблока", "E23D3D", "heal"}, {"ghast", "из слезы гаста", "CFE8F0", "heal"},
        {"feather", "из перьев", "F0F0F0", "slow_falling"}, {"phantom", "из мембраны", "B7C4E0", "slow_falling"},
        {"spider", "из паучьего глаза", "8A2440", "poison"}, {"glow", "из светопыли", "FFD65A", "night_vision"},
        {"prismarine", "из призмарина", "5BA89A", "water_breathing"}, {"ice", "из льда", "9BD4FF", "slow"},
        {"snow", "из снега", "EFFBFF", "slow"}, {"bone", "из кости", "E8E4D0", "knockback"},
        {"stone", "из камня", "8A8A8A", "knockback"}, {"stick", "из дерева", "9C6B30", ""},
        {"plank", "из дерева", "B8945F", ""}, {"log", "из дерева", "6B5030", ""}, {"wood", "из дерева", "9C6B30", ""}
    };

    private static final String[][] COLORS = {
        {" красн", "E23D3D"}, {" син", "2F5BD0"}, {" голуб", "4AEDD9"}, {" зелен", "2EAD4B"}, {" зелён", "2EAD4B"},
        {" желт", "F6D32D"}, {" жёлт", "F6D32D"}, {" золот", "F9D849"}, {" черн", "2A2A2A"}, {" чёрн", "2A2A2A"},
        {" бел", "F2F2F2"}, {" фиолет", "8E44AD"}, {" оранж", "FF8C1A"}, {" розов", "FF77B0"}, {" серебр", "D8D8D8"}
    };

    static JsonObject workbench(List<ItemStack> grid) {
        List<String> paths = paths(grid);
        int sticks = Collections.frequency(paths, "stick");
        int others = paths.size() - sticks;
        String shapes;
        if (others == 0) shapes = "spear stick stakes";
        else if (sticks == 0) shapes = others >= 4 ? "hammer orb ring" : "orb gem ring";
        else shapes = others >= 3 ? "pickaxe hammer axe" : others == 2 ? "sword axe scythe" : "sword spear dagger";
        JsonArray results = new JsonArray();
        for (String id : shapes.split(" ")) results.add(spec(Sprites.shape(id), grid));
        JsonObject out = new JsonObject();
        out.add("results", results);
        return out;
    }

    static JsonObject engineer(ItemStack only, List<ItemStack> grid, String wish) {
        List<String> paths = paths(grid);
        String shape = shapeWord(wish);
        if (shape == null && only != null) shape = ItemFactory.shapeOf(only);
        if (shape == null) shape = paths.contains("stick") ? "wand" : "gem";
        JsonObject s = spec(Sprites.shape(shape), grid);
        if (only != null && !Abilities.data(only).getString("name").isEmpty())
            s.addProperty("name", Abilities.data(only).getString("name"));
        s.addProperty("description", "По желанию: " + (wish.length() > 90 ? wish.substring(0, 90) + "..." : wish));
        int because = wish.toLowerCase().indexOf("потому что");
        s.addProperty("reason", because >= 0 ? wish.substring(because + 10).trim() : "так велел инженер");
        if (!requested(wish).isEmpty()) s.remove("abilities"); // только то, что просили
        if (only != null && ItemFactory.keepsBase(only)) s.remove("name"); // броня и т. п. сохраняют своё имя
        require(s, only, grid, wish);
        return s;
    }

    /** Что игрок назвал словами, обязательно появляется в предмете, даже если ИИ это пропустил. */
    static void require(JsonObject spec, ItemStack only, List<ItemStack> grid, String wish) {
        String shape = shapeWord(wish);
        if (shape == null && only != null) shape = ItemFactory.shapeOf(only);
        if (shape != null) spec.addProperty("shape", shape);
        if (words(goal(wish)).contains(" блок")) spec.addProperty("block", true);
        Map<String, Integer> need = inherited(grid); // прежние свойства предметов сохраняются
        if (!Scripts.any(spec)) need.putAll(requested(wish)); // своё поведение от ИИ не дублируем
        if (spec.has("abilities") && spec.get("abilities").isJsonArray())
            for (JsonElement e : spec.getAsJsonArray("abilities")) {
                if (!e.isJsonObject()) continue;
                Abilities.Ability a = Abilities.find(ItemFactory.str(e.getAsJsonObject(), "type", 30));
                if (a != null) need.putIfAbsent(a.id(), ItemFactory.num(e.getAsJsonObject(), "power", 1, 5, 2));
            }
        if (need.isEmpty() && !Scripts.any(spec)) need.put("damage", 2);
        spec.add("abilities", list(need));
        Integer color = colorWord(wish);
        if (color != null && !spec.has("pixels") && !spec.has("draw"))
            spec.add("colors", colors(String.format("%06X", color), accent(need)));
    }

    private static String words(String wish) {
        String w = " " + wish.toLowerCase().replaceAll("[^\\p{L}\\p{Nd}]+", " ").trim() + " ";
        return w.replace("огнеупор", "несгораем").replace("огнестойк", "несгораем").replace(" не гор", " несгораем");
    }

    private static Map<String, Integer> inherited(List<ItemStack> grid) {
        Map<String, Integer> found = new LinkedHashMap<>();
        for (ItemStack s : grid) {
            CompoundTag old = Abilities.data(s);
            for (Abilities.Ability a : Abilities.ALL)
                if (old.contains(a.id())) found.merge(a.id(), old.getInt(a.id()), Math::max);
        }
        return found;
    }

    /** Часть пожелания до "потому что": в ней сказано, что сделать. */
    private static String goal(String wish) {
        int i = wish.toLowerCase().indexOf("потому что");
        return i > 0 ? wish.substring(0, i) : wish;
    }

    static Map<String, Integer> requested(String wish) {
        Map<String, Integer> found = find(goal(wish));
        return found.isEmpty() ? find(wish) : found;
    }

    private static Map<String, Integer> find(String text) {
        String w = words(text);
        int power = w.contains("очень") || w.contains("сильн") || w.contains("мощн") || w.contains("огромн") ? 4 : 2;
        Map<String, Integer> found = new LinkedHashMap<>();
        for (Abilities.Ability a : Abilities.ALL)
            for (String word : a.words().split("\\|"))
                if (w.contains(word)) { found.put(a.id(), power); break; }
        return found;
    }

    static String shapeWord(String wish) {
        String w = words(goal(wish));
        for (Sprites.Shape s : Sprites.ALL)
            for (String word : s.words().split("\\|"))
                if (w.contains(word)) return s.id();
        return null;
    }

    static Integer colorWord(String wish) {
        String w = words(goal(wish));
        for (String[] c : COLORS) if (w.contains(c[0])) return Integer.parseInt(c[1], 16);
        return null;
    }

    /** Готовые образцы для творческой вкладки: работают без нейросети. */
    static List<ItemStack> examples() {
        return List.of(
                example("spear", "Огненное копьё", "4AEDD9", "в наконечнике тлеет уголёк", "fire:2", "reach:1"),
                example("pickaxe", "Кирка проходчика", "D8D8D8", "помнит форму целой шахты", "area:1", "mining:2"),
                custom("""
                    {"name":"Кото-пушка","description":"Стреляет котами","reason":"внутри очень недовольный кот",
                     "draw":[{"type":"rect","from":[2,6],"to":[11,8],"color":"#6E6E78"},
                             {"type":"rect","from":[11,5],"to":[13,9],"color":"#B9B9C4"},
                             {"type":"line","from":[4,9],"to":[3,13],"r":2,"color":"#8B5A2B"},
                             {"type":"circle","from":[7,4],"r":1,"color":"#E8A13A"}],
                     "scripts":[{"on":"use","cooldown":1,"text":"стреляет котами",
                       "commands":["aishoot minecraft:cat 1.6","playsound minecraft:entity.cat.ambient player @a ~ ~ ~"]}]}"""),
                custom("""
                    {"name":"Тостер","description":"Выдаёт хлеб","reason":"внутри всегда есть свежий ломтик",
                     "model":[{"from":[2,0,4],"to":[14,8,12],"color":"#C8C8D0"},
                              {"from":[4,8,5],"to":[12,11,7],"color":"#C68E4A"},
                              {"from":[4,8,9],"to":[12,11,11],"color":"#D9A45B"},
                              {"from":[14,3,7],"to":[15,6,9],"color":"#2B2B2B"}],
                     "scripts":[{"on":"use","cooldown":10,"text":"поджаривает и выдаёт хлеб",
                       "commands":["give @s minecraft:bread 1","playsound minecraft:block.lever.click player @a ~ ~ ~"]}]}"""),
                custom("""
                    {"name":"Метеоритный жезл","description":"Роняет метеор туда, куда смотришь","reason":"в нём осколок звезды",
                     "draw":[{"type":"line","from":[2,14],"to":[10,6],"color":"#5B3A8E"},
                             {"type":"circle","from":[11,4],"r":2,"color":"#FF7A1A"},
                             {"type":"dot","from":[11,4],"color":"#FFE66B"}],
                     "scripts":[{"on":"use_at","cooldown":5,"text":"вызывает метеор",
                       "commands":["summon minecraft:fireball ~ ~25 ~ {ExplosionPower:2b,power:[0.0,-0.1,0.0]}"]}]}"""),
                custom("""
                    {"name":"Реактивный кристалл","description":"Рывок вперёд и мягкая посадка","reason":"внутри сжатый воздух",
                     "draw":[{"type":"line","from":[8,2],"to":[4,8],"r":2,"color":"#6FE3FF"},
                             {"type":"line","from":[8,2],"to":[11,8],"r":2,"color":"#6FE3FF"},
                             {"type":"rect","from":[5,8],"to":[11,10],"color":"#2A9DC4"},
                             {"type":"line","from":[7,12],"to":[7,14],"color":"#FF8C1A"}],
                     "scripts":[{"on":"use","cooldown":3,"text":"рывок по взгляду",
                       "commands":["aimotion 1.6 0.8","effect give @s minecraft:slow_falling 6 0 true",
                                   "particle minecraft:cloud ~ ~ ~ 0.3 0.1 0.3 0.05 30"]}]}"""),
                custom("""
                    {"name":"Магнит","description":"Притягивает вещи и опыт","reason":"намагничен молнией",
                     "draw":[{"type":"rect","from":[3,3],"to":[5,11],"color":"#D62828"},
                             {"type":"rect","from":[10,3],"to":[12,11],"color":"#D62828"},
                             {"type":"rect","from":[5,9],"to":[10,11],"color":"#D62828"},
                             {"type":"rect","from":[3,3],"to":[5,4],"color":"#E8E8E8"},
                             {"type":"rect","from":[10,3],"to":[12,4],"color":"#E8E8E8"}],
                     "scripts":[{"on":"held","cooldown":0,"text":"тянет всё к себе",
                       "commands":["tp @e[type=item,distance=..8] @s","tp @e[type=experience_orb,distance=..8] @s"]}]}"""),
                custom("""
                    {"name":"Камень жизни","description":"Лечит при нажатии","reason":"в камне бьётся сердце","block":true,
                     "colors":["#3FAE5A","#FFFFFF","#1E5E30"],
                     "pixels":["cccccccccccccccc","caaaaaaaaaaaaaac","caaaaaaaaaaaaaac","caaaaaabbaaaaaac",
                               "caaaaaabbaaaaaac","caaaaaabbaaaaaac","caaabbbbbbbbaaac","caaabbbbbbbbaaac",
                               "caaaaaabbaaaaaac","caaaaaabbaaaaaac","caaaaaabbaaaaaac","caaaaaaaaaaaaaac",
                               "caaaaaaaaaaaaaac","caaaaaaaaaaaaaac","caaaaaaaaaaaaaac","cccccccccccccccc"],
                     "scripts":[{"on":"use","cooldown":8,"text":"лечит того, кто нажал",
                       "commands":["effect give @p minecraft:regeneration 5 2","particle minecraft:heart ~ ~1 ~ 0.5 0.3 0.5 0.1 8"]}]}"""));
    }

    private static ItemStack custom(String json) {
        return ItemFactory.create(JsonParser.parseString(json).getAsJsonObject());
    }

    private static ItemStack example(String shape, String name, String color, String reason, String... abilities) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (String a : abilities) {
            String[] part = a.split(":");
            map.put(part[0], Integer.parseInt(part[1]));
        }
        JsonObject s = new JsonObject();
        s.addProperty("shape", shape);
        s.addProperty("name", name);
        s.addProperty("description", Sprites.shape(shape).about());
        s.addProperty("reason", reason);
        s.add("abilities", list(map));
        s.add("colors", colors(color, accent(map)));
        return ItemFactory.create(s);
    }

    private static JsonObject spec(Sprites.Shape shape, List<ItemStack> grid) {
        List<String> paths = paths(grid);
        String[] material = material(paths);
        Map<String, Integer> abilities = specials(paths);
        inherited(grid).forEach((type, power) -> abilities.merge(type, power, Math::max));
        abilities.merge(shape.ability(), 1, Math::max);
        JsonObject s = new JsonObject();
        s.addProperty("shape", shape.id());
        s.addProperty("name", shape.noun() + " " + material[1]);
        s.addProperty("description", shape.about());
        s.addProperty("reason", "свойства достались от ингредиентов");
        s.addProperty("count", shape.id().equals("stakes") ? 4 : 1);
        s.add("abilities", list(abilities));
        s.add("colors", colors(material[2], accent(abilities)));
        return s;
    }

    private static List<String> paths(List<ItemStack> grid) {
        List<String> out = new ArrayList<>();
        for (ItemStack s : grid) {
            if (s.isEmpty()) continue;
            String id = s.getItem() instanceof PartItem ? PartItem.source(s) // осколки считаются своим материалом
                    : String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem()));
            out.add(id.replace("minecraft:", ""));
        }
        return out;
    }

    private static boolean is(String path, String key) {
        if (key.contains("_")) return path.contains(key);
        for (String part : path.split("_"))
            if (part.startsWith(key) || key.equals("stone") && part.endsWith(key)) return true;
        return false;
    }

    private static String[] material(List<String> paths) {
        String[] wood = null;
        for (String p : paths)
            for (String[] m : MATERIALS)
                if (is(p, m[0])) {
                    if (!m[3].isEmpty()) return m;
                    wood = m;
                    break;
                }
        if (wood != null) return wood;
        int color = 0x808080 | (String.join(",", paths).hashCode() & 0x7F7F7F);
        return new String[] {"", "из неведомого", String.format("%06X", color), ""};
    }

    private static Map<String, Integer> specials(List<String> paths) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String p : paths) {
            boolean first = true;
            for (String[] m : MATERIALS)
                if (!m[3].isEmpty() && is(p, m[0])) {
                    if (first || !m[0].equals("stone")) out.merge(m[3], 1, Integer::sum);
                    first = false;
                }
        }
        out.replaceAll((k, v) -> Math.min(5, v));
        return out;
    }

    private static JsonArray list(Map<String, Integer> abilities) {
        JsonArray array = new JsonArray();
        abilities.forEach((type, power) -> {
            JsonObject o = new JsonObject();
            o.addProperty("type", type);
            o.addProperty("power", power);
            array.add(o);
        });
        return array;
    }

    private static String accent(Map<String, Integer> a) {
        if (a.containsKey("fire") || a.containsKey("fireball")) return "FF8C1A";
        if (a.containsKey("lightning") || a.containsKey("strike")) return "FFE94A";
        if (a.containsKey("poison")) return "7BD62A";
        if (a.containsKey("slow")) return "9BD4FF";
        if (a.containsKey("heal") || a.containsKey("vampirism")) return "E2304F";
        if (a.containsKey("teleport")) return "2BD1B0";
        return "FFF3C4";
    }

    private static JsonArray colors(String main, String accent) {
        JsonArray array = new JsonArray();
        array.add(main);
        array.add("8B5A2B");
        array.add(accent);
        return array;
    }
}
