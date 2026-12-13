package com.skysquid.utils;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

@Mod(SkySquidMod.ID)
public class SkySquidMod {
    public static final String ID = "skysquidutils";
    public static final Logger LOG = LoggerFactory.getLogger(ID);
    public static Config config = new Config();

    public SkySquidMod() {
        config = Config.load();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, AnimConfig.SPEC, "skysquidutils.toml");
        Net.register();
        installAnimations();

        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener((LivingAttackEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !Game.allowDamage(p, e.getSource())) e.setCanceled(true);
        });
        bus.addListener((LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !Game.allowDeath(p, e.getSource())) e.setCanceled(true);
        });
        // prioridad más baja: solo llega si la muerte no fue cancelada
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Game.onDeath(p);
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (!e.isEndConquered() && e.getEntity() instanceof ServerPlayer p) Game.onRespawn(p);
        });
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) Game.tick(e.getServer());
        });
        bus.addListener((ServerStoppedEvent e) -> Game.clear());
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                Net.to(p, hud());
                Game.onJoin(p);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Game.onDisconnect(p);
        });

        // clic derecho sobre un tumbado = duelo
        bus.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (!(e.getEntity() instanceof ServerPlayer a)) return;
            if (Game.isBusy(a.getUUID())) {
                e.setCancellationResult(InteractionResult.FAIL);
                e.setCanceled(true);
            } else if (e.getHand() == InteractionHand.MAIN_HAND && e.getTarget() instanceof ServerPlayer v
                    && Game.startDuel(a, v)) {
                e.setCancellationResult(InteractionResult.SUCCESS);
                e.setCanceled(true);
            }
        });
        bus.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> block(e, e.getEntity()));
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> block(e, e.getEntity()));
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> block(e, e.getEntity()));
        bus.addListener((PlayerInteractEvent.LeftClickBlock e) -> block(e, e.getEntity()));
        // un golpe a un tumbado tambien inicia el duelo
        bus.addListener((AttackEntityEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer a)) return;
            if (Game.isBusy(a.getUUID())) {
                e.setCanceled(true);
            } else if (e.getTarget() instanceof ServerPlayer v && Game.canHit(v.getUUID()) && Game.startDuel(a, v)) {
                e.setCanceled(true);
            }
        });

        bus.addListener(SkySquidMod::registerCommands);
    }

    private static void block(Event event, Player player) {
        if (player instanceof ServerPlayer p && Game.isBusy(p.getUUID())) event.setCanceled(true);
    }

    /** Copia downed.animation.json a la carpeta de Morpher si todavía no está. */
    private static void installAnimations() {
        Path target = FMLPaths.GAMEDIR.get().resolve("morpher/animations/downed.animation.json");
        if (Files.exists(target)) return;
        try (InputStream in = SkySquidMod.class.getResourceAsStream("/morpher_defaults/downed.animation.json")) {
            if (in == null) return;
            Files.createDirectories(target.getParent());
            Files.copy(in, target);
        } catch (Exception e) {
            LOG.error("No pude copiar las animaciones", e);
        }
    }

    private static Net.Hud hud() {
        Config c = config;
        return new Net.Hud(c.hudVisible, c.dead, c.limit, c.corner, c.hudX, c.hudY, c.hudScale,
                c.hudFormat, c.hudColor, c.hudBackground);
    }

    public static void syncHud(MinecraftServer server) {
        Net.toAll(server, hud());
    }

    private static int change(CommandContext<CommandSourceStack> ctx, Consumer<Config> edit) {
        edit.accept(config);
        config.save();
        syncHud(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal("Contador: " + config.dead + "/" + config.limit), false);
        return 1;
    }

    private interface PlayerAction { void run(ServerPlayer p); }

    private static int each(CommandContext<CommandSourceStack> ctx, PlayerAction action) throws CommandSyntaxException {
        var players = EntityArgument.getPlayers(ctx, "jugadores");
        players.forEach(action::run);
        return players.size();
    }

    private static void registerCommands(RegisterCommandsEvent event) {
            var counter = Commands.literal("counter")
                .then(Commands.argument("muertos", IntegerArgumentType.integer(0))
                    .then(Commands.argument("limite", IntegerArgumentType.integer(0))
                        .executes(x -> change(x, c -> {
                            c.dead = IntegerArgumentType.getInteger(x, "muertos");
                            c.limit = IntegerArgumentType.getInteger(x, "limite");
                            c.hudVisible = true;
                        }))))
                .then(Commands.literal("show").executes(x -> change(x, c -> c.hudVisible = true)))
                .then(Commands.literal("hide").executes(x -> change(x, c -> c.hudVisible = false)))
                .then(Commands.literal("auto").then(Commands.argument("si", BoolArgumentType.bool())
                        .executes(x -> change(x, c -> c.autoCount = BoolArgumentType.getBool(x, "si")))))
                .then(Commands.literal("background").then(Commands.argument("si", BoolArgumentType.bool())
                        .executes(x -> change(x, c -> c.hudBackground = BoolArgumentType.getBool(x, "si")))))
                .then(Commands.literal("scale").then(Commands.argument("n", FloatArgumentType.floatArg(0.5f, 6f))
                        .executes(x -> change(x, c -> c.hudScale = FloatArgumentType.getFloat(x, "n")))))
                .then(Commands.literal("offset").then(Commands.argument("x", IntegerArgumentType.integer(0))
                        .then(Commands.argument("y", IntegerArgumentType.integer(0))
                                .executes(x -> change(x, c -> {
                                    c.hudX = IntegerArgumentType.getInteger(x, "x");
                                    c.hudY = IntegerArgumentType.getInteger(x, "y");
                                })))))
                .then(Commands.literal("text").then(Commands.argument("formato", StringArgumentType.greedyString())
                        .executes(x -> change(x, c -> c.hudFormat = StringArgumentType.getString(x, "formato")))))
                .then(Commands.literal("color").then(Commands.argument("hex", StringArgumentType.word())
                        .executes(x -> {
                            String hex = StringArgumentType.getString(x, "hex");
                            if (!hex.matches("[0-9a-fA-F]{6}")) {
                                x.getSource().sendFailure(Component.literal("Usa 6 dígitos hex, ej. FF3040"));
                                return 0;
                            }
                            return change(x, c -> c.hudColor = Integer.parseInt(hex, 16));
                        })));
            var position = Commands.literal("position");
            for (String corner : new String[]{"top_left", "top_right", "bottom_left", "bottom_right"}) {
                position.then(Commands.literal(corner).executes(x -> change(x, c -> c.corner = corner)));
            }
            counter.then(position);

            event.getDispatcher().register(Commands.literal(ID).requires(s -> s.hasPermission(2))
                .then(counter)
                .then(Commands.literal("reload").executes(x -> {
                    config = Config.load();
                    syncHud(x.getSource().getServer());
                    return 1;
                }))
                .then(Commands.literal("down").then(Commands.argument("jugadores", EntityArgument.players())
                        .executes(x -> each(x, p -> { if (!Game.isBusy(p.getUUID())) Game.down(p); }))))
                .then(Commands.literal("revive").then(Commands.argument("jugadores", EntityArgument.players())
                        .executes(x -> each(x, Game::revive))))
                .then(Commands.literal("eliminate").then(Commands.argument("jugadores", EntityArgument.players())
                        .executes(x -> each(x, p -> Game.eliminate(p, null)))))
                .then(Commands.literal("duel").then(Commands.argument("atacante", EntityArgument.player())
                        .then(Commands.argument("tumbado", EntityArgument.player())
                                .executes(x -> Game.startDuel(EntityArgument.getPlayer(x, "atacante"),
                                        EntityArgument.getPlayer(x, "tumbado")) ? 1 : 0)))));
    }
}
