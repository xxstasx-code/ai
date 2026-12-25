package com.aiworkshop;

import com.google.gson.*;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Превращает описание (от ИИ или встроенного генератора) в предмет с видом и поведением. */
final class ItemFactory {
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V"};
    static final String RULES = rules();

    static ItemStack create(JsonObject spec) {
        boolean block = isBlock(spec);
        ItemStack stack = new ItemStack(block ? AiWorkshop.AI_BLOCK_ITEM.get() : AiWorkshop.AI_ITEM.get());
        CompoundTag tag = stack.getOrCreateTagElement(Abilities.TAG);
        Sprites.Shape shape = Sprites.shape(str(spec, "shape", 20));
        int[] colors = Sprites.colors(spec);
        String name = str(spec, "name", 40);
        tag.putString("name", name.isEmpty() ? shape.noun() : name);
        tag.putString("shape", shape.id());
        tag.putIntArray("pix", Sprites.paint(shape, colors, spec));
        String tool = str(spec, "tool", 10);
        boolean ownTool = !tool.isEmpty() && !tool.equals("none");
        tag.putString("tool", ownTool ? tool : shape.tool());
        tag.putFloat("base_damage", shape.damage());
        tag.putFloat("base_speed", shape.speed());
        tag.putFloat("base_reach", shape.reach());
        boolean single = shape.single() || ownTool;
        tag.putBoolean("single", single);
        if (spec.has("model") && spec.get("model").isJsonArray()) model(tag, spec.getAsJsonArray("model"));
        abilities(stack, spec);
        stack.setCount(single ? 1 : num(spec, "count", 1, 16, 1));
        return stack;
    }

    static boolean isBlock(JsonObject spec) {
        return spec.has("block") && spec.get("block").isJsonPrimitive() && spec.get("block").getAsBoolean();
    }

    /** Обычный предмет остаётся собой, но получает новые имя и свойства. */
    static ItemStack decorate(ItemStack base, JsonObject spec) {
        ItemStack stack = base.copyWithCount(1);
        String name = str(spec, "name", 40);
        if (!name.isEmpty()) stack.setHoverName(Component.literal(name));
        abilities(stack, spec);
        return stack;
    }

    /** Броню, луки, еду, блоки и прочие особые вещи не заменяем: им добавляются свойства. */
    static boolean keepsBase(ItemStack s) {
        Item i = s.getItem();
        return !(i instanceof TieredItem || i instanceof TridentItem || i == AiWorkshop.AI_ITEM.get()
                || i.getClass() == Item.class);
    }

    static String shapeOf(ItemStack s) {
        Item i = s.getItem();
        if (i instanceof SwordItem) return "sword";
        if (i instanceof PickaxeItem) return "pickaxe";
        if (i instanceof AxeItem) return "axe";
        if (i instanceof ShovelItem) return "shovel";
        if (i instanceof HoeItem) return "scythe";
        if (i instanceof TridentItem) return "spear";
        String shape = Abilities.data(s).getString("shape");
        return shape.isEmpty() ? null : shape;
    }

    private static void abilities(ItemStack stack, JsonObject spec) {
        CompoundTag tag = stack.getOrCreateTagElement(Abilities.TAG);
        ListTag lore = new ListTag();
        line(lore, str(spec, "description", 120), ChatFormatting.GRAY);
        String reason = str(spec, "reason", 160);
        if (!reason.isEmpty()) line(lore, "Почему: " + reason, ChatFormatting.DARK_PURPLE);
        if (spec.has("abilities") && spec.get("abilities").isJsonArray())
            for (JsonElement e : spec.getAsJsonArray("abilities")) {
                if (!e.isJsonObject()) continue;
                Abilities.Ability a = Abilities.find(str(e.getAsJsonObject(), "type", 30));
                if (a == null) continue;
                int power = num(e.getAsJsonObject(), "power", 1, 5, 1);
                tag.putInt(a.id(), power);
                line(lore, a.when() + ": " + a.label() + " " + ROMAN[power], ChatFormatting.AQUA);
            }
        Scripts.write(tag, lore, spec);
        attributes(tag, spec);
        stack.getOrCreateTagElement("display").put("Lore", lore);
    }

    static void line(ListTag lore, String text, ChatFormatting color) {
        if (!text.isEmpty()) lore.add(StringTag.valueOf(
                Component.Serializer.toJson(Component.literal(text).withStyle(color))));
    }

    /** Любые атрибуты игры, действующие, пока предмет в руке. */
    private static void attributes(CompoundTag tag, JsonObject spec) {
        if (!spec.has("attributes") || !spec.get("attributes").isJsonArray()) return;
        ListTag list = new ListTag();
        for (JsonElement e : spec.getAsJsonArray("attributes")) {
            if (list.size() >= 8) break;
            try {
                JsonObject a = e.getAsJsonObject();
                String id = a.get("id").getAsString().trim();
                double amount = a.get("amount").getAsDouble();
                if (id.isEmpty() || amount == 0 || !Double.isFinite(amount)) continue;
                CompoundTag entry = new CompoundTag();
                entry.putString("id", id);
                entry.putDouble("amount", limit(id, amount));
                list.add(entry);
            } catch (Exception ignored) { } // пропускаем кривую запись
        }
        if (!list.isEmpty()) tag.put("attr", list);
    }

    /** Чтобы предмет не разгонял игрока до телепортации и не подбрасывал в космос. */
    private static double limit(String id, double v) {
        if (id.contains("movement_speed")) return Math.max(-0.09, Math.min(0.2, v));
        if (id.contains("gravity")) return Math.max(-0.07, Math.min(0.1, v));
        return Math.max(-100, Math.min(100, v));
    }

    static JsonArray attributesToJson(CompoundTag tag) {
        JsonArray out = new JsonArray();
        ListTag list = tag.getList("attr", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            JsonObject a = new JsonObject();
            a.addProperty("id", list.getCompound(i).getString("id"));
            a.addProperty("amount", list.getCompound(i).getDouble("amount"));
            out.add(a);
        }
        return out;
    }

    private static void model(CompoundTag tag, JsonArray boxes) {
        ListTag list = new ListTag();
        for (JsonElement e : boxes) {
            if (list.size() >= 64) break;
            try {
                JsonObject b = e.getAsJsonObject();
                int[] v = new int[7];
                for (int i = 0; i < 3; i++) {
                    v[i] = Math.max(0, Math.min(16, b.getAsJsonArray("from").get(i).getAsInt()));
                    v[i + 3] = Math.max(0, Math.min(16, b.getAsJsonArray("to").get(i).getAsInt()));
                }
                v[6] = Sprites.hex(b.get("color").getAsString(), 0x808080);
                list.add(new IntArrayTag(v));
            } catch (Exception ignored) { } // пропускаем кривую деталь
        }
        if (!list.isEmpty()) tag.put("model", list);
    }

    static String str(JsonObject o, String key, int max) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive()) return "";
        String s = e.getAsString().trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    static int num(JsonObject o, String key, int min, int max, int fallback) {
        try {
            return Math.max(min, Math.min(max, o.get(key).getAsInt()));
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String rules() {
        StringBuilder abilities = new StringBuilder();
        for (Abilities.Ability a : Abilities.ALL) abilities.append(a.id()).append(' ');
        return "Делай именно то, что просят: это может быть любая вещь, а не только оружие и инструменты. "
                + "Каждый предмет - JSON: name, description, reason (почему он так работает) - по-русски; "
                + "colors - 2-8 цветов #RRGGBB; "
                + "pixels - нарисуй саму вещь: 16 строк по 16 символов, '.' пусто, 'a' первый цвет из colors, "
                + "'b' второй и так далее, с тёмным контуром; "
                + "draw - если не получается pixels: фигуры {type: line|rect|circle|dot, from:[x,y], to:[x,y], r, "
                + "color:\"#RRGGBB\"}, x и y от 0 до 15, y вниз; "
                + "model - объёмная форма (по желанию): кубики {from:[x,y,z], to:[x,y,z], color}, 0..16, y вверх; "
                + "block: true, только если просят блок; tool: none|sword|pickaxe|axe|shovel|hoe; "
                + "attributes - бонусы, пока предмет в руке: {id, amount}; id из generic.attack_damage, "
                + "generic.attack_speed, generic.movement_speed (0.02..0.1), generic.max_health, generic.armor, "
                + "generic.knockback_resistance, generic.luck, forge:entity_reach, forge:block_reach, forge:swim_speed, "
                + "forge:step_height_addition, forge:entity_gravity (-0.06..0.05); "
                + "abilities - готовые свойства {type, power 1..5}: " + abilities + "; "
                + "scripts - ЛЮБОЕ своё поведение: {on, commands, cooldown (секунды), text (что происходит, по-русски)}. "
                + "on: use (ПКМ; @s игрок; ^ ^ ^5 - пять блоков перед ним), use_at (ПКМ; ~ ~ ~ - место, куда смотрит "
                + "игрок), hit (удар; @s цель, @p игрок), held (каждую секунду в руке), break (сломан блок; ~ ~ ~ - он), "
                + "jump (прыжок), sneak (присел). "
                + "commands - команды Minecraft 1.20.1 без '/': summon, effect, particle, playsound, setblock, fill, tp, "
                + "damage, give, execute и другие. Есть ещё aishoot <существо> <скорость> [nbt] - выстрелить любым "
                + "существом или снарядом по взгляду, и aimotion <вперёд> <вверх> - толкнуть @s. "
                + "Пример: {\"on\":\"use\",\"commands\":[\"aishoot minecraft:pig 1.5\"],\"cooldown\":1,"
                + "\"text\":\"стреляет свиньями\"}.";
    }

    /** Схема ответа: Ollama с ней не может ответить не по форме. */
    static JsonObject schema(boolean three, boolean solid) {
        JsonArray abilities = new JsonArray();
        for (Abilities.Ability a : Abilities.ALL) abilities.add(a.id());
        JsonArray triggers = new JsonArray();
        for (String t : Scripts.TRIGGERS.keySet()) triggers.add(t);
        String string = "{\"type\":\"string\"}";
        String numbers = "{\"type\":\"array\",\"items\":{\"type\":\"integer\"}}";
        String figure = object("\"type\":{\"type\":\"string\",\"enum\":[\"line\",\"rect\",\"circle\",\"dot\"]},"
                + "\"from\":" + numbers + ",\"to\":" + numbers + ",\"r\":{\"type\":\"integer\"},\"color\":" + string,
                "\"type\",\"from\",\"color\"");
        String box = object("\"from\":" + numbers + ",\"to\":" + numbers + ",\"color\":" + string,
                "\"from\",\"to\",\"color\"");
        String attribute = object("\"id\":" + string + ",\"amount\":{\"type\":\"number\"}", "\"id\",\"amount\"");
        String ability = object("\"type\":{\"type\":\"string\",\"enum\":" + abilities + "},\"power\":{\"type\":\"integer\"}",
                "\"type\",\"power\"");
        String script = object("\"on\":{\"type\":\"string\",\"enum\":" + triggers + "},\"commands\":"
                + array(string, 1, 8) + ",\"cooldown\":{\"type\":\"integer\"},\"text\":" + string,
                "\"on\",\"commands\",\"text\"");
        String item = object("\"name\":" + string + ",\"description\":" + string + ",\"reason\":" + string
                + ",\"colors\":" + array(string, 2, 8) + ",\"draw\":" + array(figure, 3, 16)
                + (solid ? ",\"model\":" + array(box, 2, 40) : "")
                + ",\"tool\":{\"type\":\"string\",\"enum\":[\"none\",\"sword\",\"pickaxe\",\"axe\",\"shovel\",\"hoe\"]}"
                + ",\"attributes\":" + array(attribute, 0, 4) + ",\"abilities\":" + array(ability, 0, 3)
                + ",\"scripts\":" + array(script, 0, 5),
                "\"name\",\"description\",\"reason\",\"colors\",\"draw\"," + (solid ? "\"model\"," : "") + "\"scripts\"");
        String text = three ? object("\"results\":" + array(item, 3, 3), "\"results\"") : item;
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static String object(String properties, String required) {
        return "{\"type\":\"object\",\"properties\":{" + properties + "},\"required\":[" + required + "]}";
    }

    private static String array(String items, int min, int max) {
        return "{\"type\":\"array\",\"minItems\":" + min + ",\"maxItems\":" + max + ",\"items\":" + items + "}";
    }
}
