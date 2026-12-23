package com.aiworkshop;

import com.google.gson.*;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

public class Abilities {
    static final String TAG = "aiworkshop";
    static final String LIST = "lightning, fire, knockback, poison, damage (при ударе); heal, speed, jump, invisibility (по правой кнопке)";
    private static final Set<String> KNOWN = Set.of("lightning", "fire", "knockback", "poison", "damage",
            "heal", "speed", "jump", "invisibility");
    private static final Set<String> BANNED = Set.of("air", "command_block", "chain_command_block",
            "repeating_command_block", "command_block_minecart", "structure_block", "jigsaw", "barrier",
            "bedrock", "debug_stick", "light", "end_portal_frame", "spawner", "knowledge_book");

    private static String str(JsonObject o, String key, int max) {
        String s = o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static int num(JsonObject o, String key, int min, int max) {
        int v = o.has(key) ? o.get(key).getAsInt() : min;
        return Math.max(min, Math.min(max, v));
    }

    /** Записывает имя, причину и свойства, которые придумал ИИ, в предмет. */
    static final String MODEL_HINT = " Поле model: массив до 24 параллелепипедов "
            + "{\"from\":[x,y,z],\"to\":[x,y,z],\"color\":\"#RRGGBB\"}, координаты от 0 до 16, y вверх. "
            + "Поле block: true, если это блок, который можно поставить.";

    static boolean hasModel(JsonObject o) {
        return o.has("model") && o.get("model").isJsonArray() && !o.getAsJsonArray("model").isEmpty();
    }

    static ItemStack custom(JsonObject o) {
        boolean block = o.has("block") && o.get("block").getAsBoolean();
        return new ItemStack(block ? AiWorkshop.AI_BLOCK_ITEM.get() : AiWorkshop.AI_ITEM.get());
    }

    private static void model(CompoundTag tag, JsonObject o) {
        ListTag boxes = new ListTag();
        for (JsonElement e : o.getAsJsonArray("model")) {
            if (boxes.size() >= 24) break;
            try {
                JsonObject b = e.getAsJsonObject();
                int[] v = new int[7];
                for (int i = 0; i < 3; i++) {
                    v[i] = Math.max(0, Math.min(16, b.getAsJsonArray("from").get(i).getAsInt()));
                    v[i + 3] = Math.max(0, Math.min(16, b.getAsJsonArray("to").get(i).getAsInt()));
                }
                v[6] = Integer.parseInt(b.get("color").getAsString().replace("#", ""), 16);
                boxes.add(new IntArrayTag(v));
            } catch (Exception ignored) { } // пропускаем кривую деталь
        }
        tag.put("model", boxes);
    }

    static void apply(ItemStack stack, JsonObject o) {
        String name = str(o, "name", 40);
        if (!name.isEmpty()) stack.setHoverName(Component.literal(name));
        CompoundTag tag = stack.getOrCreateTagElement(TAG);
        ListTag lore = new ListTag();
        lore(lore, str(o, "description", 120), ChatFormatting.GRAY);
        String reason = str(o, "reason", 160);
        if (!reason.isEmpty()) lore(lore, "Почему: " + reason, ChatFormatting.DARK_PURPLE);
        if (hasModel(o)) model(tag, o);
        if (o.has("abilities")) for (JsonElement e : o.getAsJsonArray("abilities")) {
            JsonObject a = e.getAsJsonObject();
            String type = str(a, "type", 20);
            if (!KNOWN.contains(type)) continue;
            int power = num(a, "power", 1, 5);
            tag.putInt(type, power);
            lore(lore, "Свойство: " + type + " " + power, ChatFormatting.AQUA);
        }
        stack.getOrCreateTagElement("display").put("Lore", lore);
    }

    private static void lore(ListTag list, String text, ChatFormatting color) {
        if (!text.isEmpty()) list.add(StringTag.valueOf(
                Component.Serializer.toJson(Component.literal(text).withStyle(color))));
    }

    static ItemStack create(JsonObject o) {
        if (hasModel(o)) {
            ItemStack made = custom(o);
            made.setCount(num(o, "count", 1, 16));
            apply(made, o);
            return made;
        }
        ResourceLocation id = ResourceLocation.tryParse(str(o, "item", 80));
        if (id == null || BANNED.contains(id.getPath()) || id.getPath().endsWith("spawn_egg")) return ItemStack.EMPTY;
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        stack.setCount(Math.min(num(o, "count", 1, 16), stack.getMaxStackSize()));
        apply(stack, o);
        return stack;
    }

    @SubscribeEvent
    public void onHit(LivingHurtEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof Player p)) return;
        CompoundTag t = p.getMainHandItem().getTagElement(TAG);
        if (t == null) return;
        LivingEntity target = e.getEntity();
        if (t.contains("damage")) e.setAmount(e.getAmount() + 2 * t.getInt("damage"));
        if (t.contains("fire")) target.setSecondsOnFire(2 * t.getInt("fire"));
        if (t.contains("poison")) target.addEffect(new MobEffectInstance(MobEffects.POISON, 40 * t.getInt("poison")));
        if (t.contains("knockback")) target.knockback(0.5 * t.getInt("knockback"),
                p.getX() - target.getX(), p.getZ() - target.getZ());
        if (t.contains("lightning") && p.level() instanceof ServerLevel level
                && !p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem())) {
            p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), 100);
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(target.position());
                level.addFreshEntity(bolt);
            }
        }
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickItem e) {
        Player p = e.getEntity();
        ItemStack s = e.getItemStack();
        CompoundTag t = s.getTagElement(TAG);
        if (t == null || p.level().isClientSide || p.getCooldowns().isOnCooldown(s.getItem())) return;
        boolean used = false;
        if (t.contains("heal")) { p.heal(2 * t.getInt("heal")); used = true; }
        used |= effect(p, t, "speed", MobEffects.MOVEMENT_SPEED);
        used |= effect(p, t, "jump", MobEffects.JUMP);
        used |= effect(p, t, "invisibility", MobEffects.INVISIBILITY);
        if (used) p.getCooldowns().addCooldown(s.getItem(), 400);
    }

    private boolean effect(Player p, CompoundTag t, String key, MobEffect effect) {
        if (!t.contains(key)) return false;
        p.addEffect(new MobEffectInstance(effect, 200, t.getInt(key) - 1));
        return true;
    }
}
