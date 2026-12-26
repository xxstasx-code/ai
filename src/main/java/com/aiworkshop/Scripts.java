package com.aiworkshop;

import com.google.gson.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.CompoundTagArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Своё поведение предметов: ИИ пишет команды игры, а мод выполняет их по событию. */
final class Scripts {
    static final Map<String, String> TRIGGERS = new LinkedHashMap<>();
    static {
        TRIGGERS.put("use", "ПКМ");
        TRIGGERS.put("use_at", "ПКМ по цели");
        TRIGGERS.put("hit", "Удар");
        TRIGGERS.put("held", "В руке");
        TRIGGERS.put("break", "Копание");
        TRIGGERS.put("jump", "Прыжок");
        TRIGGERS.put("sneak", "Присесть");
    }

    private static final Set<String> ALLOWED = Set.of("aishoot", "aimotion", "say", "tellraw", "title", "particle",
            "playsound", "stopsound", "effect", "summon", "setblock", "fill", "clone", "tp", "teleport", "damage",
            "kill", "give", "xp", "experience", "time", "weather", "enchant", "attribute", "data", "tag", "execute",
            "ride", "item", "loot", "scoreboard", "spreadplayers");

    /** Пока выполняются команды, свойства предметов не запускаются повторно. */
    static boolean running;
    private static final Map<String, Long> READY = new HashMap<>();

    private static String normalize(String command) {
        String c = command.trim();
        while (c.startsWith("/")) c = c.substring(1);
        return c;
    }

    /** Исправляет частые ошибки нейросетей в командах. */
    static String repair(String command) {
        String c = normalize(command).replace("@target", "@s").replace("@player", "@p")
                .replace("@enemy", "@e[type=!minecraft:player,distance=..5,limit=1]");
        String[] w = c.split("\\s+");
        if (w[0].equals("effect")) {
            if (w.length > 2 && !w[1].equals("give") && !w[1].equals("clear")) c = "effect give " + c.substring(c.indexOf(w[1]));
            c = c.replace("minecraft:slow ", "minecraft:slowness ").replace(" slow ", " slowness ")
                    .replace("minecraft:jump ", "minecraft:jump_boost ").replace(" jump ", " jump_boost ")
                    .replace(" regen ", " regeneration ");
        }
        if (w[0].equals("summon") && w.length > 1 && (w[1].equals("lightning") || w[1].equals("minecraft:lightning")))
            c = c.replaceFirst(w[1], "minecraft:lightning_bolt");
        if (w.length == 2) {
            switch (w[0]) {
                case "summon" -> c += " ~ ~ ~";
                case "particle" -> c += " ~ ~1 ~ 0.3 0.5 0.3 0.02 20";
                case "playsound" -> c += " player @a ~ ~ ~";
                case "give" -> { if (!w[1].startsWith("@")) c = "give @s " + w[1]; }
                default -> { }
            }
        }
        return c;
    }

    /** Не даёт предмету управлять сервером или сносить полмира. */
    static boolean safe(String command) {
        if (command.length() > 500 || command.contains("\n")) return false;
        for (String part : command.split(" run ")) {
            String[] words = part.trim().split("\\s+");
            String root = words[0].replace("minecraft:", "");
            if (!ALLOWED.contains(root)) return false;
            if (root.equals("kill") && (!part.contains("type=") || part.contains("type=player")
                    || part.contains("type=!"))) return false;
            if (root.equals("fill") || root.equals("clone") || root.equals("setblock"))
                for (int i = 1; i < words.length; i++) {
                    String n = words[i].replaceFirst("^[~^]", "");
                    if (n.matches("-?\\d+(\\.\\d+)?") && Math.abs(Double.parseDouble(n)) > 16) return false;
                }
        }
        return true;
    }

    /** null, если команда годится. */
    private static String problem(MinecraftServer server, String command) {
        if (!safe(command)) return "эта команда запрещена";
        CommandSourceStack source = server.createCommandSourceStack().withPermission(2);
        ParseResults<CommandSourceStack> parsed = server.getCommands().getDispatcher().parse(command, source);
        if (parsed.getReader().canRead())
            return parsed.getExceptions().isEmpty() ? "непонятно: " + parsed.getReader().getRemaining()
                    : parsed.getExceptions().values().iterator().next().getMessage();
        return parsed.getContext().getLastChild().getCommand() == null ? "команда не дописана" : null;
    }

    private static List<JsonObject> objects(JsonObject json, String key) {
        List<JsonObject> list = new ArrayList<>();
        if (json.has(key) && json.get(key).isJsonArray())
            for (JsonElement e : json.getAsJsonArray(key)) if (e.isJsonObject()) list.add(e.getAsJsonObject());
        return list;
    }

    private static List<String> commands(JsonObject script) {
        List<String> list = new ArrayList<>();
        if (script.has("commands") && script.get("commands").isJsonArray())
            for (JsonElement e : script.getAsJsonArray("commands"))
                if (e.isJsonPrimitive()) list.add(repair(e.getAsString()));
        return list;
    }

    static boolean any(JsonObject spec) {
        return objects(spec, "scripts").stream().anyMatch(s -> !commands(s).isEmpty());
    }

    /** problems - что не сработало, lost - сколько действий пропало совсем. */
    record Check(String problems, int lost) { }

    /** Убирает неработающие команды. Пропавшее целиком действие заменяется готовым свойством по его описанию. */
    static Check clean(MinecraftServer server, JsonObject json) {
        StringBuilder problems = new StringBuilder();
        int shown = 0, lost = 0;
        List<JsonObject> specs = json.has("results") ? objects(json, "results") : List.of(json);
        for (JsonObject spec : specs)
            for (JsonObject script : objects(spec, "scripts")) {
                JsonArray good = new JsonArray();
                List<String> all = commands(script);
                for (String command : all) {
                    String problem = problem(server, command);
                    if (problem == null) good.add(command);
                    else if (shown++ < 6) problems.append(command).append(" -> ").append(problem).append('\n');
                }
                script.add("commands", good);
                if (good.size() == 0 && !all.isEmpty()) {
                    Map<String, Integer> ready = Offline.requested(ItemFactory.str(script, "text", 200));
                    if (ready.isEmpty()) lost++;
                    else ItemFactory.addAbilities(spec, ready);
                }
            }
        return new Check(problems.toString(), lost);
    }

    /** Переносит сценарии из описания в предмет и подписывает их. */
    static void write(CompoundTag tag, ListTag lore, JsonObject spec) {
        ListTag list = new ListTag();
        for (JsonObject script : objects(spec, "scripts")) {
            String on = ItemFactory.str(script, "on", 10);
            List<String> commands = commands(script);
            commands.removeIf(c -> !safe(c));
            if (!TRIGGERS.containsKey(on) || commands.isEmpty() || list.size() >= 8) continue;
            String text = ItemFactory.str(script, "text", 100);
            CompoundTag entry = new CompoundTag();
            entry.putString("on", on);
            entry.putString("text", text);
            entry.putInt("wait", ItemFactory.num(script, "cooldown", 0, 600, 1) * 20);
            ListTag stored = new ListTag();
            for (int i = 0; i < commands.size() && i < 12; i++) stored.add(StringTag.valueOf(commands.get(i)));
            entry.put("cmds", stored);
            list.add(entry);
            ItemFactory.line(lore, TRIGGERS.get(on) + ": " + (text.isEmpty() ? "особое действие" : text), ChatFormatting.GOLD);
        }
        if (!list.isEmpty()) tag.put("scripts", list);
    }

    static JsonArray toJson(CompoundTag tag) {
        JsonArray out = new JsonArray();
        ListTag list = tag.getList("scripts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            JsonObject script = new JsonObject();
            script.addProperty("on", entry.getString("on"));
            script.addProperty("text", entry.getString("text"));
            script.addProperty("cooldown", entry.getInt("wait") / 20);
            JsonArray commands = new JsonArray();
            ListTag stored = entry.getList("cmds", Tag.TAG_STRING);
            for (int c = 0; c < stored.size(); c++) commands.add(stored.getString(c));
            script.add("commands", commands);
            out.add(script);
        }
        return out;
    }

    /** При улучшении старое поведение остаётся, если новое не заняло то же событие. */
    static void keep(JsonObject spec, CompoundTag old) {
        JsonArray merged = new JsonArray();
        Set<String> taken = new HashSet<>();
        for (JsonObject s : objects(spec, "scripts"))
            if (!commands(s).isEmpty()) {
                merged.add(s);
                taken.add(ItemFactory.str(s, "on", 10));
            }
        for (JsonElement e : toJson(old))
            if (!taken.contains(e.getAsJsonObject().get("on").getAsString())) merged.add(e);
        spec.add("scripts", merged);
    }

    /** Команды - по сути читы, поэтому на чужом сервере нужен статус администратора. */
    private static boolean allowed(ServerPlayer p) {
        return p.hasPermissions(2) || p.server.isSingleplayerOwner(p.getGameProfile());
    }

    /** Выполняет сценарии события и возвращает перезарядку в тиках. */
    static int run(ServerPlayer p, ItemStack stack, String on, Entity as, Vec3 at) {
        if (running) return 0;
        ListTag list = Abilities.data(stack).getList("scripts", Tag.TAG_COMPOUND);
        int longest = 0;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.getString("on").equals(on)) continue;
            if (!allowed(p)) {
                p.displayClientMessage(Component.literal("Команды предметов доступны только администратору"), true);
                return 0;
            }
            int wait = entry.getInt("wait");
            long now = p.level().getGameTime();
            String key = p.getUUID() + on + i + stack.getHoverName().getString();
            Long ready = READY.get(key);
            if (ready != null && now < ready && ready - now <= wait) continue;
            READY.put(key, now + wait);
            CommandSourceStack source = p.createCommandSourceStack().withEntity(as).withPosition(at)
                    .withRotation(p.getRotationVector()).withPermission(2).withSuppressedOutput();
            ListTag commands = entry.getList("cmds", Tag.TAG_STRING);
            running = true;
            try {
                for (int c = 0; c < commands.size(); c++)
                    if (safe(commands.getString(c)))
                        p.server.getCommands().performPrefixedCommand(source, commands.getString(c));
            } finally {
                running = false;
            }
            longest = Math.max(longest, Math.max(1, wait));
        }
        return longest;
    }

    /** Две свои команды: выстрелить чем угодно и толкнуть существо (ванильные этого не умеют). */
    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("aimotion").requires(s -> s.hasPermission(2))
                .then(Commands.argument("forward", DoubleArgumentType.doubleArg(-4, 4))
                        .then(Commands.argument("up", DoubleArgumentType.doubleArg(-4, 4))
                                .executes(Scripts::motion))));
        dispatcher.register(Commands.literal("aishoot").requires(s -> s.hasPermission(2))
                .then(Commands.argument("entity", ResourceLocationArgument.id())
                        .then(Commands.argument("speed", DoubleArgumentType.doubleArg(0, 5))
                                .executes(ctx -> shoot(ctx, new CompoundTag()))
                                .then(Commands.argument("nbt", CompoundTagArgument.compoundTag())
                                        .executes(ctx -> shoot(ctx, CompoundTagArgument.getCompoundTag(ctx, "nbt")))))));
    }

    private static int motion(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Entity e = ctx.getSource().getEntityOrException();
        double forward = DoubleArgumentType.getDouble(ctx, "forward");
        Vec3 look = e.getLookAngle();
        e.setDeltaMovement(look.x * forward, DoubleArgumentType.getDouble(ctx, "up"), look.z * forward);
        e.hurtMarked = true;
        e.fallDistance = 0;
        return 1;
    }

    private static int shoot(CommandContext<CommandSourceStack> ctx, CompoundTag extra) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Entity shooter = source.getEntityOrException();
        ServerLevel level = source.getLevel();
        CompoundTag nbt = extra.copy();
        nbt.putString("id", ResourceLocationArgument.getId(ctx, "entity").toString());
        Vec3 look = shooter.getLookAngle();
        Vec3 from = shooter.getEyePosition().add(look);
        Entity flying = EntityType.loadEntityRecursive(nbt, level, e -> {
            e.moveTo(from.x, from.y - 0.2, from.z, shooter.getYRot(), shooter.getXRot());
            return e;
        });
        if (flying == null) return 0;
        double speed = DoubleArgumentType.getDouble(ctx, "speed");
        flying.setDeltaMovement(look.x * speed, look.y * speed, look.z * speed);
        if (flying instanceof Projectile projectile) projectile.setOwner(shooter);
        if (flying instanceof AbstractHurtingProjectile ball) { // огненные шары летят за счёт своей тяги
            ball.xPower = look.x * 0.1;
            ball.yPower = look.y * 0.1;
            ball.zPower = look.z * 0.1;
        }
        level.addFreshEntity(flying);
        return 1;
    }
}
