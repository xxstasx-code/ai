package com.aiworkshop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Свойства предметов: список и то, как они работают в игре. */
public class Abilities {
    static final String TAG = "aiworkshop";

    /** words - части слов, по которым свойство узнаётся в пожелании игрока. */
    record Ability(String id, String label, String when, String words) { }

    static final List<Ability> ALL = List.of(
            new Ability("damage", "Урон", "В руке", "урон|острый|острее|мощн|сильнее бь"),
            new Ability("attack_speed", "Скорость атаки", "В руке", "атакует быстр|быстро бь|быстрее бь|скорость атаки"),
            new Ability("move_speed", "Быстрый бег", "В руке", "бегать|бежать| бег "),
            new Ability("health", "Здоровье", "В руке", "здоровья| хп |сердец|больше жизн"),
            new Ability("armor", "Броня", "В руке", "брон|защит"),
            new Ability("reach", "Дальность", "В руке", "дальн|длинн|достава"),
            new Ability("luck", "Удача", "В руке", "удач|везени|везуч"),
            new Ability("fire", "Огонь", "Удар", "огн|огон|поджиг|поджог|жжёт|жжет|горит|горет|пламя|пламен"),
            new Ability("lightning", "Молния", "Удар", "молни| гром|грозов| гроз"),
            new Ability("poison", "Яд", "Удар", " яд |ядом|ядов|отрав"),
            new Ability("slow", "Замедление", "Удар", "замедл|морож|замороз|мороз|ледян|холод"),
            new Ability("knockback", "Отбрасывание", "Удар", "отбрас|откид|отталк"),
            new Ability("vampirism", "Вампиризм", "Удар", "вампир|высас|кровоп"),
            new Ability("explosion", "Взрыв", "Удар", "взрыв|взорв"),
            new Ability("heal", "Лечение", "ПКМ", " леч|вылеч|излеч|исцел|восстанав|регенер"),
            new Ability("speed", "Рывок скорости", "ПКМ", "ускор|скорост"),
            new Ability("jump", "Высокий прыжок", "ПКМ", "прыж|прыг"),
            new Ability("invisibility", "Невидимость", "ПКМ", "невидим"),
            new Ability("teleport", "Телепорт", "ПКМ", "телепорт|перемещ"),
            new Ability("fireball", "Огненный шар", "ПКМ", "огненный шар|огненные шар|огненными шар|фаербол|фаерболл|стреля"),
            new Ability("strike", "Призыв молнии", "ПКМ", "вызывает молни|призывает молни|призыв молни"),
            new Ability("levitation", "Левитация", "ПКМ", "летат|летал|летае|полет|полёт|левит"),
            new Ability("night_vision", "Ночное зрение", "В руке", "ночн|темнот"),
            new Ability("water_breathing", "Дыхание под водой", "В руке", "под водой|дыша"),
            new Ability("fire_resistance", "Огнестойкость", "В руке", "несгораем| лав"),
            new Ability("slow_falling", "Мягкое падение", "В руке", "падени|парит|паря|планир"),
            new Ability("mining", "Быстрая добыча", "Копание", "копа|добыва|добыч|ломает|рубит"),
            new Ability("area", "Копает 3x3", "Копание", "3х3|3x3|площад|област"),
            new Ability("vibrate", "Вибрация", "Зажать ПКМ", "вибр|дрож|тряс"));

    static Ability find(String type) {
        for (Ability a : ALL) if (a.id().equalsIgnoreCase(type) || a.label().equalsIgnoreCase(type)) return a;
        return null;
    }

    /** Данные ИИ-предмета; пустые, если это обычный предмет. */
    static CompoundTag data(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(TAG);
        return tag == null ? new CompoundTag() : tag;
    }

    static boolean toolFits(ItemStack stack, BlockState state) {
        return switch (data(stack).getString("tool")) {
            case "pickaxe" -> state.is(BlockTags.MINEABLE_WITH_PICKAXE);
            case "axe" -> state.is(BlockTags.MINEABLE_WITH_AXE);
            case "shovel" -> state.is(BlockTags.MINEABLE_WITH_SHOVEL);
            case "hoe" -> state.is(BlockTags.MINEABLE_WITH_HOE);
            default -> false;
        };
    }

    @SubscribeEvent
    public void attributes(ItemAttributeModifierEvent e) {
        CompoundTag t = e.getItemStack().getTagElement(TAG);
        EquipmentSlot slot = e.getItemStack().getItem() instanceof Equipable q ? q.getEquipmentSlot() : EquipmentSlot.MAINHAND;
        if (t == null || e.getSlotType() != slot) return;
        double reach = t.getFloat("base_reach") + t.getInt("reach");
        add(e, Attributes.ATTACK_DAMAGE, "damage", t.getFloat("base_damage") + 2.0 * t.getInt("damage"));
        add(e, Attributes.ATTACK_SPEED, "attack_speed", t.getFloat("base_speed") + 0.4 * t.getInt("attack_speed"));
        add(e, Attributes.MOVEMENT_SPEED, "move_speed", 0.02 * t.getInt("move_speed"));
        add(e, Attributes.MAX_HEALTH, "health", 4.0 * t.getInt("health"));
        add(e, Attributes.ARMOR, "armor", 3.0 * t.getInt("armor"));
        add(e, Attributes.LUCK, "luck", t.getInt("luck"));
        add(e, ForgeMod.BLOCK_REACH.get(), "block_reach", reach);
        add(e, ForgeMod.ENTITY_REACH.get(), "entity_reach", reach);
        ListTag own = t.getList("attr", Tag.TAG_COMPOUND); // любые атрибуты, придуманные ИИ
        for (int i = 0; i < own.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(own.getCompound(i).getString("id"));
            Attribute attribute = id == null ? null : ForgeRegistries.ATTRIBUTES.getValue(id);
            if (attribute != null) add(e, attribute, "attr" + i, own.getCompound(i).getDouble("amount"));
        }
    }

    private static void add(ItemAttributeModifierEvent e, Attribute attribute, String key, double value) {
        if (value == 0) return;
        UUID id = UUID.nameUUIDFromBytes((TAG + key + e.getSlotType().getName()).getBytes(StandardCharsets.UTF_8));
        e.addModifier(attribute, new AttributeModifier(id, TAG + key, value, AttributeModifier.Operation.ADDITION));
    }

    @SubscribeEvent
    public void onHit(LivingHurtEvent e) {
        // только обычный удар: взрывы и молнии предмета не должны запускать его свойства снова
        if (Scripts.running || !e.getSource().is(DamageTypes.PLAYER_ATTACK) || !(e.getSource().getEntity() instanceof Player p)) return;
        ItemStack held = p.getMainHandItem();
        CompoundTag t = held.getTagElement(TAG);
        if (t == null || !(p.level() instanceof ServerLevel level)) return;
        LivingEntity target = e.getEntity();
        if (t.contains("fire")) target.setSecondsOnFire(2 * t.getInt("fire"));
        if (t.contains("poison"))
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 40 + 30 * t.getInt("poison")));
        if (t.contains("slow"))
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, t.getInt("slow") - 1));
        if (t.contains("knockback"))
            target.knockback(0.5 * t.getInt("knockback"), p.getX() - target.getX(), p.getZ() - target.getZ());
        if (t.contains("vampirism")) p.heal(t.getInt("vampirism"));
        if (p instanceof ServerPlayer server) Scripts.run(server, held, "hit", target, target.position());
        if (p.getCooldowns().isOnCooldown(held.getItem())) return;
        if (t.contains("lightning")) { // вспышка без своего урона, чтобы не задеть игрока
            bolt(level, target.position(), true);
            e.setAmount(e.getAmount() + 3 * t.getInt("lightning"));
        }
        if (t.contains("explosion")) level.explode(p, target.getX(), target.getY(), target.getZ(),
                1 + 0.5f * t.getInt("explosion"), Level.ExplosionInteraction.NONE);
        if (t.contains("lightning") || t.contains("explosion")) p.getCooldowns().addCooldown(held.getItem(), 60);
    }

    private static void bolt(ServerLevel level, Vec3 at, boolean visualOnly) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(at);
            bolt.setVisualOnly(visualOnly);
            level.addFreshEntity(bolt);
        }
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickItem e) {
        ItemStack stack = e.getItemStack();
        CompoundTag t = stack.getTagElement(TAG);
        if (t == null || !(e.getEntity() instanceof ServerPlayer p)
                || p.getCooldowns().isOnCooldown(stack.getItem())) return;
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle();
        int wait = 0; // перезарядка в тиках
        if (t.contains("heal")) { p.heal(3 * t.getInt("heal")); wait = 100; }
        if (t.contains("speed")) { effect(p, MobEffects.MOVEMENT_SPEED, 200, t.getInt("speed")); wait = 100; }
        if (t.contains("jump")) { effect(p, MobEffects.JUMP, 200, t.getInt("jump")); wait = 100; }
        if (t.contains("invisibility")) { effect(p, MobEffects.INVISIBILITY, 100 * t.getInt("invisibility"), 1); wait = 200; }
        if (t.contains("levitation")) {
            effect(p, MobEffects.LEVITATION, 20 * t.getInt("levitation"), 2);
            effect(p, MobEffects.SLOW_FALLING, 240, 1);
            wait = 200;
        }
        if (t.contains("fireball")) {
            SmallFireball ball = new SmallFireball(level, p, look.x, look.y, look.z);
            ball.setPos(p.getX() + look.x, p.getEyeY() + look.y, p.getZ() + look.z);
            level.addFreshEntity(ball);
            wait = Math.max(wait, 20);
        }
        if (t.contains("strike")) {
            bolt(level, p.pick(48, 0, false).getLocation(), false);
            wait = Math.max(wait, 100);
        }
        if (t.contains("teleport")) {
            HitResult hit = p.pick(8 + 8 * t.getInt("teleport"), 0, false);
            if (hit.getType() == HitResult.Type.BLOCK) {
                Vec3 to = hit.getLocation().subtract(look.scale(0.8));
                p.teleportTo(to.x, to.y, to.z);
                p.fallDistance = 0;
                wait = Math.max(wait, 40);
            }
        }
        int scripted = Scripts.run(p, stack, "use", p, p.position())
                + Scripts.run(p, stack, "use_at", p, p.pick(48, 0, false).getLocation());
        if (wait > 0) p.getCooldowns().addCooldown(stack.getItem(), wait);
        if (wait > 0 || scripted > 0) p.swing(e.getHand(), true);
    }

    private static void effect(Player p, MobEffect effect, int ticks, int strength) {
        p.addEffect(new MobEffectInstance(effect, ticks, Math.max(0, strength - 1)));
    }

    private final Set<UUID> sneaking = new HashSet<>();

    /** Действуют предмет в руке и надетая броня. */
    private static List<ItemStack> active(ServerPlayer p) {
        List<ItemStack> list = new ArrayList<>();
        if (!(p.getMainHandItem().getItem() instanceof Equipable)) list.add(p.getMainHandItem());
        p.getArmorSlots().forEach(list::add);
        return list;
    }

    @SubscribeEvent
    public void onJump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            for (ItemStack s : active(p)) Scripts.run(p, s, "jump", p, p.position());
    }

    @SubscribeEvent
    public void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (!p.isShiftKeyDown()) sneaking.remove(p.getUUID());
        else if (sneaking.add(p.getUUID()))
            for (ItemStack s : active(p)) Scripts.run(p, s, "sneak", p, p.position());
        if (p.tickCount % 20 != 0) return;
        for (ItemStack s : active(p)) {
            Scripts.run(p, s, "held", p, p.position());
            CompoundTag t = s.getTagElement(TAG);
            if (t == null) continue;
            if (t.contains("night_vision")) effect(p, MobEffects.NIGHT_VISION, 260, 1);
            if (t.contains("water_breathing")) effect(p, MobEffects.WATER_BREATHING, 60, 1);
            if (t.contains("fire_resistance")) effect(p, MobEffects.FIRE_RESISTANCE, 60, 1);
            if (t.contains("slow_falling")) effect(p, MobEffects.SLOW_FALLING, 40, 1);
        }
    }

    @SubscribeEvent
    public void breakSpeed(PlayerEvent.BreakSpeed e) {
        int mining = data(e.getEntity().getMainHandItem()).getInt("mining");
        if (mining > 0) e.setNewSpeed(e.getNewSpeed() * (1 + mining));
    }

    private boolean digging; // чтобы добыча 3x3 не запускала сама себя

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent e) {
        if (digging || !(e.getPlayer() instanceof ServerPlayer p)) return;
        ItemStack held = p.getMainHandItem();
        Scripts.run(p, held, "break", p, Vec3.atCenterOf(e.getPos()));
        if (p.isShiftKeyDown() || !data(held).contains("area")) return;
        Vec3 look = p.getLookAngle();
        Direction.Axis axis = Direction.getNearest(look.x, look.y, look.z).getAxis();
        digging = true;
        try {
            for (int a = -1; a <= 1; a++)
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    BlockPos pos = switch (axis) {
                        case X -> e.getPos().offset(0, a, b);
                        case Y -> e.getPos().offset(a, 0, b);
                        case Z -> e.getPos().offset(a, b, 0);
                    };
                    BlockState state = p.level().getBlockState(pos);
                    if (!state.isAir() && (state.is(e.getState().getBlock()) || held.isCorrectToolForDrops(state)))
                        p.gameMode.destroyBlock(pos);
                }
        } finally {
            digging = false;
        }
    }
}
