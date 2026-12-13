package com.skysquid.utils;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Toda la lógica del servidor: tumbados, duelos y remates. */
public final class Game {
    private static final UUID FREEZE = UUID.fromString("6f1c0d2a-7b7e-4c55-9d0b-51a7c3b0e9f1");
    private static final int COUNTDOWN = 40;

    private static final class Spot {
        Vec3 pos;
        float yaw;
        final int since = ticks;
        int left = AnimConfig.SECONDS.get() * 20;   // 0 = sin limite
        Spot(Vec3 pos, float yaw) { this.pos = pos; this.yaw = yaw; }
    }

    private static final class Duel {
        int id, age, endAge = -1, extra;
        UUID attacker, victim;
        String keys;
        int[] score = new int[2];          // 0 = atacante, 1 = tumbado
        int[] last = {-1, -1};
        boolean victimWon;
    }

    private static final Map<UUID, Spot> downed = new HashMap<>();
    private static final Map<UUID, Spot> frozen = new HashMap<>();   // atacantes en duelo
    private static final List<Duel> duels = new ArrayList<>();
    private static final Set<UUID> eliminating = new HashSet<>();
    private static final List<Map.Entry<Integer, Runnable>> later = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static int nextId = 1;
    private static int ticks;

    public static void clear() {
        downed.clear(); frozen.clear(); duels.clear(); eliminating.clear(); later.clear();
    }

    public static boolean isDowned(UUID id) { return downed.containsKey(id); }

    private static Duel duelOf(UUID id) {
        for (Duel d : duels) if (d.attacker.equals(id) || d.victim.equals(id)) return d;
        return null;
    }

    public static boolean isBusy(UUID id) { return downed.containsKey(id) || duelOf(id) != null; }

    // ---------- daño y muerte ----------

    public static boolean allowDamage(ServerPlayer p, DamageSource source) {
        if (eliminating.contains(p.getUUID()) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        if (duelOf(p.getUUID()) != null) return false;
        return !(SkySquidMod.config.downedInvulnerable && isDowned(p.getUUID()));
    }

    /** false = cancelar la muerte y tumbar. */
    public static boolean allowDeath(ServerPlayer p, DamageSource source) {
        // /kill y el vacío sí matan
        if (!SkySquidMod.config.downedEnabled || eliminating.contains(p.getUUID())
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || isDowned(p.getUUID())) return true;
        Duel d = duelOf(p.getUUID());
        if (d != null) return true;
        down(p);
        return false;
    }

    public static void onDeath(ServerPlayer p) {
        boolean wasBusy = isBusy(p.getUUID());
        Duel d = duelOf(p.getUUID());
        if (d != null) cancel(p.getServer(), d, p.getUUID());
        downed.remove(p.getUUID());
        eliminating.remove(p.getUUID());
        if (wasBusy) release(p);
        if (SkySquidMod.config.autoCount) {
            SkySquidMod.config.dead = Math.min(SkySquidMod.config.dead + 1, SkySquidMod.config.limit);
            SkySquidMod.config.save();
            SkySquidMod.syncHud(p.getServer());
        }
    }

    public static void onRespawn(ServerPlayer p) {
        // Morpher restaura su estado al reaparecer; limpiamos un poco después
        schedule(10, () -> { if (!isBusy(p.getUUID())) restore(p); });
    }

    // ---------- tumbar / levantar ----------

    public static void down(ServerPlayer p) {
        p.stopRiding();
        p.setHealth(1.0f);
        p.removeAllEffects();
        p.clearFire();
        downed.put(p.getUUID(), new Spot(p.position(), p.getYRot()));
        freeze(p, true);
        pose(p);
        lock(p, p.getYRot(), true);
        p.displayClientMessage(Component.literal("§cEstás tumbado."), true);
    }

    public static void revive(ServerPlayer p) {
        Duel d = duelOf(p.getUUID());
        if (d != null) cancel(p.getServer(), d, null);
        if (downed.remove(p.getUUID()) == null) return;
        p.setHealth(p.getMaxHealth() * SkySquidMod.config.reviveHealth);
        release(p);
    }

    public static void eliminate(ServerPlayer victim, ServerPlayer attacker) {
        eliminating.add(victim.getUUID());
        if (attacker != null) victim.hurt(victim.damageSources().playerAttack(attacker), 100000f);
        if (victim.isAlive()) victim.kill();
        eliminating.remove(victim.getUUID());
    }

    private static void release(ServerPlayer p) {
        frozen.remove(p.getUUID());
        freeze(p, false);
        lock(p, 0, false);
        restore(p);
    }

    private static void pose(ServerPlayer p) {
        List<String> commands = new ArrayList<>(List.of(
                "morpher {player} visible true",
                "morpher {player} set anim " + AnimConfig.FILE.get()));
        if (AnimConfig.SPECIAL_POSE.get()) commands.add("morpher {player} specialpose true");
        run(p, commands);
        // margen para que Morpher cambie de archivo antes del emote
        schedule(3, () -> {
            if (isDowned(p.getUUID()) && duelOf(p.getUUID()) == null) emote(p, AnimConfig.DOWNED.get());
        });
    }

    private static void restore(ServerPlayer p) {
        List<String> commands = new ArrayList<>();
        commands.add("morpher {player} stop");
        if (AnimConfig.SPECIAL_POSE.get()) commands.add("morpher {player} specialpose false");
        commands.add("morpher {player} set anim " + AnimConfig.RESTORE_FILE.get());
        run(p, commands);
    }

    /** Para que seguir pegando justo al tumbar no arranque el duelo sin querer. */
    public static boolean canHit(UUID id) {
        Spot s = downed.get(id);
        return s != null && ticks - s.since >= AnimConfig.HIT_DELAY.get();
    }

    // ---------- duelo ----------

    public static boolean startDuel(ServerPlayer attacker, ServerPlayer victim) {
        if (!isDowned(victim.getUUID()) || duelOf(victim.getUUID()) != null || isBusy(attacker.getUUID())
                || attacker == victim || !attacker.isAlive() || attacker.isSpectator()) return false;

        Spot spot = downed.get(victim.getUUID());
        float yaw = spot.yaw + 180f;   // el de arriba mira hacia la cabeza del tumbado
        attacker.stopRiding();
        frozen.put(attacker.getUUID(), new Spot(spot.pos, yaw));
        attacker.connection.teleport(spot.pos.x, spot.pos.y, spot.pos.z, yaw, 30f);
        freeze(attacker, true);
        lock(attacker, yaw, true);
        lock(victim, spot.yaw, true);
        run(attacker, List.of("morpher {player} set anim " + AnimConfig.FILE.get()));

        Duel d = new Duel();
        d.attacker = attacker.getUUID();
        d.victim = victim.getUUID();
        duels.add(d);
        // un tick de margen para que Morpher cambie el archivo de animación
        schedule(3, () -> {
            if (!duels.contains(d)) return;
            emote(attacker, AnimConfig.DUEL_TOP.get());
            emote(victim, AnimConfig.DUEL_BOTTOM.get());
        });
        begin(d, attacker, victim, SkySquidMod.config.rounds);
        return true;
    }

    private static void begin(Duel d, ServerPlayer a, ServerPlayer v, int rounds) {
        String letters = "ABCDEFGKMOQRU";   // las teclas que tienen textura
        StringBuilder keys = new StringBuilder();
        char prev = 0;
        while (keys.length() < rounds) {
            char c = letters.charAt(RANDOM.nextInt(letters.length()));
            if (c != prev) keys.append(prev = c);
        }
        d.id = nextId++;
        d.age = 0;
        d.keys = keys.toString();
        d.score = new int[2];
        d.last = new int[]{-1, -1};
        int slot = SkySquidMod.config.slotTicks;
        Net.to(a, new Net.DuelStart(d.id, d.keys, COUNTDOWN, slot, v.getGameProfile().getName()));
        Net.to(v, new Net.DuelStart(d.id, d.keys, COUNTDOWN, slot, a.getGameProfile().getName()));
    }

    public static void press(ServerPlayer p, Net.Press press) {
        Duel d = duelOf(p.getUUID());
        if (d == null || d.endAge >= 0 || press.duel() != d.id) return;
        int side = p.getUUID().equals(d.attacker) ? 0 : 1;
        int round = press.round();
        // cada ronda cuenta una vez y no puede llegar antes de tiempo
        if (round <= d.last[side] || round >= d.keys.length()
                || d.age + 40 < COUNTDOWN + round * SkySquidMod.config.slotTicks) return;
        d.last[side] = round;
        if (press.hit()) d.score[side]++;
        ServerPlayer a = player(p.getServer(), d.attacker), v = player(p.getServer(), d.victim);
        if (a != null) Net.to(a, new Net.Score(d.score[0], d.score[1]));
        if (v != null) Net.to(v, new Net.Score(d.score[1], d.score[0]));
    }

    private static void finish(MinecraftServer server, Duel d) {
        ServerPlayer a = player(server, d.attacker), v = player(server, d.victim);
        if (a == null || v == null) { cancel(server, d, a == null ? d.attacker : d.victim); return; }
        if (d.score[0] == d.score[1] && d.extra < 3) {     // empate: muerte súbita
            d.extra++;
            a.displayClientMessage(Component.literal("§e¡Empate! Ronda extra"), true);
            v.displayClientMessage(Component.literal("§e¡Empate! Ronda extra"), true);
            begin(d, a, v, 3);
            return;
        }
        d.victimWon = d.score[1] >= d.score[0];
        Net.to(a, new Net.DuelEnd(!d.victimWon));
        Net.to(v, new Net.DuelEnd(d.victimWon));
        if (d.victimWon) {
            emote(v, AnimConfig.FREED_WINNER.get());
            emote(a, AnimConfig.FREED_LOSER.get());
            d.endAge = d.age + AnimConfig.FREED_TICKS.get();
        } else {
            emote(a, AnimConfig.FINISH_ATTACKER.get());
            emote(v, AnimConfig.FINISH_VICTIM.get());
            d.endAge = d.age + AnimConfig.FINISH_TICKS.get();
        }
    }

    private static void resolve(MinecraftServer server, Duel d) {
        ServerPlayer a = player(server, d.attacker), v = player(server, d.victim);
        if (a == null || v == null) { cancel(server, d, a == null ? d.attacker : d.victim); return; }
        duels.remove(d);
        release(a);
        if (d.victimWon) {
            revive(v);
            float health = a.getHealth() - SkySquidMod.config.attackerDamage;
            if (health > 0) a.setHealth(health);
            else down(a);
        } else {
            downed.remove(v.getUUID());
            release(v);
            eliminate(v, a);
        }
    }

    /** Se interrumpe el duelo (alguien salió o murió). El tumbado sigue tumbado salvo que se vaya el atacante. */
    private static void cancel(MinecraftServer server, Duel d, UUID gone) {
        duels.remove(d);
        ServerPlayer a = player(server, d.attacker), v = player(server, d.victim);
        if (a != null) { Net.to(a, new Net.DuelEnd(false)); release(a); }
        frozen.remove(d.attacker);
        if (v != null) {
            Net.to(v, new Net.DuelEnd(false));
            if (d.attacker.equals(gone)) revive(v);
            else if (!d.victim.equals(gone)) pose(v);
        }
    }

    public static void onDisconnect(ServerPlayer p) {
        Duel d = duelOf(p.getUUID());
        if (d != null) cancel(p.getServer(), d, p.getUUID());
    }

    /** Salir del servidor no sirve para librarse: vuelve tumbado. */
    public static void onJoin(ServerPlayer p) {
        Spot s = downed.get(p.getUUID());
        sendLocks(p);
        if (s == null) { freeze(p, false); return; }
        schedule(20, () -> {
            if (!isDowned(p.getUUID()) || p.hasDisconnected()) return;
            freeze(p, true);
            pose(p);
            lock(p, s.yaw, true);
        });
    }

    // ---------- tick ----------

    public static void tick(MinecraftServer server) {
        ticks++;
        List<Runnable> due = new ArrayList<>();
        later.removeIf(e -> { if (e.getKey() > ticks) return false; due.add(e.getValue()); return true; });
        due.forEach(Runnable::run);

        downed.forEach((id, spot) -> hold(server, id, spot));
        frozen.forEach((id, spot) -> hold(server, id, spot));

        countdown(server);

        for (Duel d : new ArrayList<>(duels)) {
            if (!duels.contains(d)) continue;
            d.age++;
            if (d.endAge >= 0) {
                if (d.age >= d.endAge) resolve(server, d);
                continue;
            }
            int timeout = COUNTDOWN + d.keys.length() * SkySquidMod.config.slotTicks + 40;
            boolean bothDone = d.last[0] == d.keys.length() - 1 && d.last[1] == d.keys.length() - 1;
            if (bothDone || d.age >= timeout) finish(server, d);
        }
    }

    /** Tiempo de tumbado: corre solo si esta conectado y no esta en duelo. */
    private static void countdown(MinecraftServer server) {
        List<ServerPlayer> expired = new ArrayList<>();
        downed.forEach((id, spot) -> {
            ServerPlayer p = player(server, id);
            if (spot.left <= 0 || p == null || !p.isAlive() || duelOf(id) != null) return;
            if (--spot.left == 0) expired.add(p);
            else if (AnimConfig.SHOW_TIME.get() && spot.left % 20 == 0) {
                p.displayClientMessage(Component.literal("§cTumbado: " + spot.left / 20 + "s"), true);
            }
        });
        for (ServerPlayer p : expired) {
            if (AnimConfig.ON_TIMEOUT.get().equals("revivir")) {
                revive(p);
            } else {
                downed.remove(p.getUUID());
                release(p);
                eliminate(p, null);
            }
        }
    }

    private static void hold(MinecraftServer server, UUID id, Spot s) {
        ServerPlayer p = player(server, id);
        if (p == null || !p.isAlive()) return;
        double dx = p.getX() - s.pos.x, dz = p.getZ() - s.pos.z;
        if (p.getY() < s.pos.y - 0.5) s.pos = new Vec3(s.pos.x, p.getY(), s.pos.z);   // que pueda caer
        else if (dx * dx + dz * dz > 0.04) p.connection.teleport(s.pos.x, s.pos.y, s.pos.z, p.getYRot(), p.getXRot());
    }

    // ---------- utilidades ----------

    private static ServerPlayer player(MinecraftServer server, UUID id) {
        return server.getPlayerList().getPlayer(id);
    }

    private static void schedule(int delay, Runnable r) { later.add(Map.entry(ticks + delay, r)); }

    private static void freeze(ServerPlayer p, boolean on) {
        AttributeInstance i = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (i == null) return;
        i.removeModifier(FREEZE);
        if (on) i.addTransientModifier(new AttributeModifier(FREEZE, "skysquid_freeze", -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static void lock(ServerPlayer p, float yaw, boolean active) {
        Net.toAll(p.getServer(), new Net.PoseLock(p.getId(), yaw, active));
    }

    /** Quien entra tarde también necesita saber quién está bloqueado. */
    private static void sendLocks(ServerPlayer viewer) {
        downed.forEach((id, spot) -> sendLock(viewer, id, spot.yaw));
        frozen.forEach((id, spot) -> sendLock(viewer, id, spot.yaw));
    }

    private static void sendLock(ServerPlayer viewer, UUID id, float yaw) {
        ServerPlayer p = player(viewer.getServer(), id);
        if (p != null) Net.to(viewer, new Net.PoseLock(p.getId(), yaw, true));
    }

    private static void emote(ServerPlayer p, String anim) {
        if (anim.isBlank()) return;
        // comillas solo si el nombre tiene caracteres que el comando no acepta sueltos
        String name = anim.matches("[A-Za-z0-9_.+-]+") ? anim : "\"" + anim + "\"";
        run(p, List.of(AnimConfig.EMOTE_COMMAND.get().replace("{anim}", name)));
    }

    private static void run(ServerPlayer p, List<String> commands) {
        MinecraftServer server = p.getServer();
        for (String command : commands) {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    command.replace("{player}", p.getGameProfile().getName()));
        }
    }
}
