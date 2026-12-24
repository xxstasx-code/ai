package com.aiworkshop;

import com.google.gson.*;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Превращает описание (от ИИ или встроенного генератора) в предмет с текстурой и свойствами. */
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
        tag.putString("tool", shape.tool());
        tag.putFloat("base_damage", shape.damage());
        tag.putFloat("base_speed", shape.speed());
        tag.putFloat("base_reach", shape.reach());
        tag.putBoolean("single", shape.single());
        if (spec.has("model") && spec.get("model").isJsonArray()) model(tag, spec.getAsJsonArray("model"));
        if (block && !tag.contains("model")) cube(tag, colors);
        abilities(stack, spec);
        stack.setCount(shape.single() ? 1 : num(spec, "count", 1, 16, 1));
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
        stack.getOrCreateTagElement("display").put("Lore", lore);
    }

    private static void line(ListTag lore, String text, ChatFormatting color) {
        if (!text.isEmpty()) lore.add(StringTag.valueOf(
                Component.Serializer.toJson(Component.literal(text).withStyle(color))));
    }

    private static void model(CompoundTag tag, JsonArray boxes) {
        ListTag list = new ListTag();
        for (JsonElement e : boxes) {
            if (list.size() >= 24) break;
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

    private static void cube(CompoundTag tag, int[] colors) {
        ListTag list = new ListTag();
        list.add(new IntArrayTag(new int[] {1, 0, 1, 15, 14, 15, colors[0]}));
        list.add(new IntArrayTag(new int[] {3, 14, 3, 13, 16, 13, colors[2]}));
        tag.put("model", list);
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
        StringBuilder shapes = new StringBuilder();
        for (Sprites.Shape s : Sprites.ALL) shapes.append(s.id()).append(' ');
        StringBuilder abilities = new StringBuilder();
        for (Abilities.Ability a : Abilities.ALL)
            abilities.append(a.id()).append(" (").append(a.label()).append(", ").append(a.when()).append("); ");
        return "Каждый предмет - JSON: name (название по-русски), description, reason (почему он так работает, по-русски), "
                + "shape (одно из: " + shapes + "), colors (три цвета #RRGGBB: основной, рукоять, акцент), "
                + "abilities (массив из 1-4 объектов {type, power}, power от 1 до 5). "
                + "Свойства обязательны и должны подходить ингредиентам и желанию. Доступные type: " + abilities
                + "По желанию pixels: 16 строк по 16 символов (. пусто, a основной, b светлый, o контур, "
                + "h рукоять, g тёмная рукоять, c акцент). block: true, только если просят блок.";
    }

    /** Схема ответа: Ollama с ней не может ответить не по форме. */
    static JsonObject schema(boolean three) {
        JsonArray shapes = new JsonArray();
        for (Sprites.Shape s : Sprites.ALL) shapes.add(s.id());
        JsonArray abilities = new JsonArray();
        for (Abilities.Ability a : Abilities.ALL) abilities.add(a.id());
        String text = "{\"type\":\"object\",\"properties\":{"
                + "\"name\":{\"type\":\"string\"},\"description\":{\"type\":\"string\"},\"reason\":{\"type\":\"string\"},"
                + "\"shape\":{\"type\":\"string\",\"enum\":" + shapes + "},"
                + "\"colors\":{\"type\":\"array\",\"items\":{\"type\":\"string\"},\"minItems\":3,\"maxItems\":3},"
                + "\"abilities\":{\"type\":\"array\",\"minItems\":1,\"maxItems\":4,\"items\":{\"type\":\"object\","
                + "\"properties\":{\"type\":{\"type\":\"string\",\"enum\":" + abilities + "},\"power\":{\"type\":\"integer\"}},"
                + "\"required\":[\"type\",\"power\"]}}},"
                + "\"required\":[\"name\",\"description\",\"reason\",\"shape\",\"colors\",\"abilities\"]}";
        if (three) text = "{\"type\":\"object\",\"properties\":{\"results\":{\"type\":\"array\",\"minItems\":3,"
                + "\"maxItems\":3,\"items\":" + text + "}},\"required\":[\"results\"]}";
        return JsonParser.parseString(text).getAsJsonObject();
    }
}
