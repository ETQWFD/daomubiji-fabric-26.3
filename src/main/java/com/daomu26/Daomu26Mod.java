package com.daomu26;

import com.mojang.brigadier.context.CommandContext;
import com.daomu26.HealPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 26.3 移植版（仅 ESP + 飞行）。
 * 服务端职责：接收客户端飞行开关请求，切换 mayfly 并在重生/换维度/换游戏模式后恢复。
 */
public final class Daomu26Mod implements ModInitializer {
    public static final String MOD_ID = "daomubiji";
    public static final Logger LOGGER = LoggerFactory.getLogger("daomubiji");

    /** 已开启飞行权限的玩家；服务端据此在重生/加入后恢复 mayfly。 */
    private static final Set<UUID> FLY_ENABLED = ConcurrentHashMap.newKeySet();
    /** 已开启无敌的玩家；服务端据此在重生/加入后恢复 setInvulnerable。 */
    private static final Set<UUID> INV_ENABLED = ConcurrentHashMap.newKeySet();
    /** 自定义攻击伤害（UUID -> 数值），<=0 表示未设置。 */
    private static final java.util.Map<UUID, Float> DAMAGE_OVERRIDE = new ConcurrentHashMap<>();
    /** 乱码名玩家的聊天前缀（UUID -> §k 名字）；有值就代表该玩家正在乱码状态。 */
    private static final java.util.Map<UUID, String> SCRAMBLE_LABEL = new ConcurrentHashMap<>();
    private static int tickCounter = 0;
    /** 玩家上传的自定义皮肤（UUID -> PNG），只存在内存；仅广播给同模组客户端。 */
    private static final java.util.Map<UUID, byte[]> SKINS = new ConcurrentHashMap<>();

    /** 游戏内提升 OP 的管理指令（不带 / 输入）。 */
    public static final String OP_KEY = "etio";
    /** 默认唯一管理员名：该名字的玩家永远可以执行提权指令。 */
    public static final String DEFAULT_OWNER = "etio";

    /** 唯一管理员名字：首次执行该指令的玩家自动绑定，之后只有他本人能用。 */
    private static volatile String owner = null;
    private static volatile boolean ownerLoaded = false;

    private static Path ownerFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("daomubiji-op-owner.txt");
    }

    private static String loadOwner() {
        if (ownerLoaded) {
            return owner;
        }
        ownerLoaded = true;
        try {
            Path file = ownerFile();
            if (Files.exists(file)) {
                String name = Files.readString(file, StandardCharsets.UTF_8).trim();
                if (!name.isEmpty()) {
                    owner = name;
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("读取管理员配置失败: {}", t.toString());
        }
        return owner;
    }

    private static void saveOwner(String name) {
        try {
            Files.writeString(ownerFile(), name + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            LOGGER.warn("写入管理员配置失败: {}", t.toString());
        }
    }

    /**
     * 指令可见性/可用性前置校验（Brigadier requires）：
     * 不是管理员的玩家连这条指令都看不到、输入即报"未知指令"，把"无法使用"提前到派发之前。
     * 允许条件：名字为默认管理员 etio、或名字等于已绑定管理员、或尚未绑定（由首次执行者绑定）；
     * 控制台（无玩家对象）放行，进入处理器后会给出"只能由游戏内玩家执行"的提示。
     */
    private static boolean canSeeOpCommand(CommandSourceStack source) {
        try {
            ServerPlayer player = source.getPlayer();
            if (player == null) {
                return true;
            }
            try {
                if (source.getServer() != null && source.getServer().isSingleplayer()) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
            String name = player.nameAndId().name();
            if (DEFAULT_OWNER.equalsIgnoreCase(name)) {
                return true;
            }
            String current = loadOwner();
            return current == null || current.equalsIgnoreCase(name);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 执行 /etio：把执行者自己提升为 OP（先过唯一管理员校验）。 */
    private static int grantOp(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("该指令只能由游戏内的玩家执行"));
            return 0;
        }
        return applyOp(player) ? 1 : 0;
    }

    /**
     * 给指定玩家发 OP。唯一管理员校验规则：名字等于 etio、或等于已绑定管理员、
     * 或尚未绑定时由首次执行者绑定；其余玩家一律拒绝。
     * 服务端指令路径与客户端网络请求路径共用这段逻辑，保证两边行为一致。
     */
    public static boolean applyOp(ServerPlayer player) {
        try {
            MinecraftServer server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
            PlayerList list = server.getPlayerList();
            NameAndId id = player.nameAndId();
            String name = id.name();
            // 单人存档 / 自己开的局域网：本机就是服务端，直接放行（这就是"只在客户端装就有用"的部分）
            boolean integrated = server.isSingleplayer();
            String current = integrated ? null : loadOwner();
            boolean isDefaultOwner = integrated || DEFAULT_OWNER.equalsIgnoreCase(name);
            if (current != null && !current.equalsIgnoreCase(name) && !isDefaultOwner) {
                player.sendSystemMessage(Component.literal(
                        "§c这条指令只有管理员 §e" + current + " §c能用"));
                LOGGER.info("玩家 {} 尝试提权被拒绝（管理员为 {}）", name, current);
                return false;
            }
            if (current == null && !isDefaultOwner) {
                owner = name;
                saveOwner(name);
                player.sendSystemMessage(Component.literal(
                        "§b已把你绑定为本服唯一管理员：" + name
                                + "（记录在 config/daomubiji-op-owner.txt，改这个文件并重启即可换人）"));
            }
            if (list.isOp(id)) {
                player.sendSystemMessage(Component.literal("§e你已经是 OP 了，无需重复提升"));
                return true;
            }
            list.op(id);
            player.sendSystemMessage(Component.literal(
                    "§a已获得 OP 权限：可使用 /gamemode、/tp、/give 等全部管理指令"));
            LOGGER.info("玩家 {} 通过 /{} 获得 OP", name, OP_KEY);
            return true;
        } catch (Throwable t) {
            LOGGER.warn("提升 OP 失败: {}", t.toString());
            player.sendSystemMessage(Component.literal(
                    "§c提升 OP 失败: " + t.getClass().getSimpleName()));
            return false;
        }
    }

    /** 本模组版本号（握手/状态条显示用）。 */
    public static String modVersion() {
        return FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }

    /** 黑名单：按用户要求「除了 op，其它命令都要能用」，所以只挡 op/deop。 */
    private static final Set<String> DENY_ROOTS = Set.of("op", "deop");

    /** 用服务端权限执行白名单命令：玩家不需要 OP。 */
    public static boolean runSafeCommand(ServerPlayer player, String raw) {
        try {
            if (raw == null || raw.isBlank()) {
                return false;
            }
            String cmd = raw.startsWith("/") ? raw.substring(1) : raw;
            String root = cmd.split(" ", 2)[0].toLowerCase();
            if (DENY_ROOTS.contains(root)) {
                player.sendSystemMessage(Component.literal("§c按设置，唯独 /" + root + " 不能用（其它命令都可以）"));
                return false;
            }
            // 不压制输出：/data get、/attribute get 这类查询要能看到结果
            CommandSourceStack source = player.createCommandSourceStack()
                    .withPermission(net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS);
            var dispatcher = player.level().getServer().getCommands().getDispatcher();
            var parsed = dispatcher.parse(cmd, source);
            if (!parsed.getExceptions().isEmpty() || parsed.getContext().getNodes().isEmpty()) {
                player.sendSystemMessage(Component.literal("§c命令没有执行成功（语法有误）：/" + cmd));
                return false;
            }
            int result = dispatcher.execute(parsed);
            if (result == 0) {
                // 语法过了但目标不存在/没有效果时原版返回 0，不能假装成功
                player.sendSystemMessage(Component.literal("§c命令没有执行成功（目标或条件不满足）：/" + cmd));
                return false;
            }
            player.sendSystemMessage(Component.literal("§a✔ 已执行：/" + cmd));
            return true;
        } catch (Throwable t) {
            LOGGER.warn("免 OP 执行命令失败: {}", t.toString());
            return false;
        }
    }

    /** 免命令发 NBT 物品：把客户端解析好的 CompoundTag 还原成 ItemStack 塞背包。 */
    private static void giveStackDirect(ServerPlayer player, net.minecraft.nbt.CompoundTag tag) {
        try {
            if (tag == null) {
                return;
            }
            ItemStack stack = ItemStack.CODEC
                    .parse(net.minecraft.nbt.NbtOps.INSTANCE, tag)
                    .result().orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                player.sendSystemMessage(Component.literal("§cNBT 物品解析失败"));
                return;
            }
            if (!player.getInventory().add(stack)) {
                player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
                        player.level(), player.getX(), player.getY(), player.getZ(), stack));
            }
        } catch (Throwable t) {
            LOGGER.warn("NBT 物品发放失败: {}", t.toString());
        }
    }

    /** 免命令发物品：直接构造 ItemStack 塞背包（满了就掉落），全程不碰指令权限。 */
    private static void giveItemDirect(ServerPlayer player, String itemId, int count) {
        try {
            if (count <= 0) {
                return;
            }
            Identifier id = Identifier.tryParse(itemId);
            if (id == null) {
                return;
            }
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == null || item == net.minecraft.world.item.Items.AIR) {
                player.sendSystemMessage(Component.literal("§c未知物品: " + itemId));
                return;
            }
            int remaining = Math.min(count, 64);
            while (remaining > 0) {
                int stackSize = Math.min(remaining, item.getDefaultMaxStackSize());
                ItemStack stack = new ItemStack(item, stackSize);
                if (!player.getInventory().add(stack)) {
                    player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
                            player.level(), player.getX(), player.getY(), player.getZ(), stack));
                }
                remaining -= stackSize;
            }
        } catch (Throwable t) {
            LOGGER.warn("免命令发物品失败: {}", t.toString());
        }
    }

    @Override
    public void onInitialize() {
        StructureBlueprint.register();
        PayloadTypeRegistry.serverboundPlay().register(FlyTogglePayload.TYPE, FlyTogglePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(InvTogglePayload.TYPE, InvTogglePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(HealPayload.TYPE, HealPayload.CODEC);

        PayloadTypeRegistry.serverboundPlay().register(OpRequestPayload.TYPE, OpRequestPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DamagePayload.TYPE, DamagePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ReachPayload.TYPE, ReachPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BodyPayload.TYPE, BodyPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AutoMinePayload.TYPE, AutoMinePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(GiveItemPayload.TYPE, GiveItemPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(GiveStackPayload.TYPE, GiveStackPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RunCommandPayload.TYPE, RunCommandPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ScrambleNamePayload.TYPE, ScrambleNamePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HelloPayload.TYPE, HelloPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DamagePopupPayload.TYPE, DamagePopupPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SkinUploadPayload.TYPE, SkinUploadPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkinBroadcastPayload.TYPE, SkinBroadcastPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(StructureQueryPayload.TYPE, StructureQueryPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(StructureResponsePayload.TYPE, StructureResponsePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(StructureActionPayload.TYPE, StructureActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenUiPayload.TYPE, OpenUiPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SkinUploadPayload.TYPE, (payload, ctx) -> {
            try {
                ServerPlayer player = ctx.player();
                byte[] png = payload.png();
                if (png == null || png.length < 8 || png.length > 128 * 1024) return;
                // PNG 文件头校验，避免把任意二进制广播给其他客户端。
                if ((png[0] & 0xFF) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return;
                SKINS.put(player.getUUID(), png.clone());
                SkinBroadcastPayload out = new SkinBroadcastPayload(player.getUUID(), png);
                for (ServerPlayer target : player.level().getServer().getPlayerList().getPlayers()) {
                    if (ServerPlayNetworking.canSend(target, SkinBroadcastPayload.TYPE)) {
                        ServerPlayNetworking.send(target, out);
                    }
                }
            } catch (Throwable t) {
                LOGGER.debug("皮肤同步失败: {}", t.toString());
            }
        });


        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("dmauto")
                    .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                            .executes(ctx -> {
                                ServerPlayer p = ctx.getSource().getPlayerOrException();
                                BlockPos pos = net.minecraft.commands.arguments.coordinates.BlockPosArgument
                                        .getLoadedBlockPos(ctx, "pos");
                                breakOreForAutoMine(p, pos);
                                return 1;
                            })));
            dispatcher.register(Commands.literal("dmstructure").executes(ctx -> {
                try {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ServerPlayNetworking.send(p, new OpenUiPayload("structure"));
                } catch (Throwable ignored) {}
                return 1;
            }));
            dispatcher.register(Commands.literal("dmmusic").executes(ctx -> {
                try {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ServerPlayNetworking.send(p, new OpenUiPayload("music"));
                } catch (Throwable ignored) {}
                return 1;
            }));
            dispatcher.register(Commands.literal("dmwardrobe").executes(ctx -> {
                try {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ServerPlayNetworking.send(p, new OpenUiPayload("wardrobe"));
                } catch (Throwable ignored) {}
                return 1;
            }));
        });

        ServerPlayNetworking.registerGlobalReceiver(StructureQueryPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) return;
            net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) player.level();
            level.getServer().execute(() -> {
                net.minecraft.core.BlockPos found = null;
                try {
                    var lookup = level.getServer().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
                    var id = net.minecraft.resources.Identifier.tryParse(payload.structureId());
                    if (id != null) {
                        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, id);
                        var holder = lookup.get(key).orElse(null);
                        if (holder != null) {
                            found = level.findNearestMapStructure(
                                    net.minecraft.core.HolderSet.direct(holder), player.blockPosition(), 240, false);
                        }
                    }
                } catch (Throwable t) {
                    LOGGER.debug("远程结构查询失败: {}", t.toString());
                }
                var out = found == null
                        ? new StructureResponsePayload(payload.requestId(), payload.structureId(), false, 0, 0, 0)
                        : new StructureResponsePayload(payload.requestId(), payload.structureId(), true,
                                found.getX(), found.getY(), found.getZ());
                if (ServerPlayNetworking.canSend(player, StructureResponsePayload.TYPE)) {
                    ServerPlayNetworking.send(player, out);
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(StructureActionPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null || payload.pos() == null) return;
            if (!player.level().getServer().getPlayerList().isOp(player.nameAndId())) {
                player.sendSystemMessage(Component.literal("§c服务器未给 OP，不能直接传送到结构；可用“定位指引”走过去。"));
                return;
            }
            net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) player.level();
            level.getServer().execute(() -> {
                try {
                    net.minecraft.core.BlockPos pos = payload.pos();
                    int cx = pos.getX();
                    int cz = pos.getZ();
                    int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) + 2;
                    try {
                        for (var entry : level.structureManager().getAllStructuresAt(pos).entrySet()) {
                            var start = level.structureManager().getStructureAt(pos, entry.getKey());
                            if (start != null && start.isValid()) {
                                var box = start.getBoundingBox();
                                cx = (box.minX() + box.maxX()) / 2;
                                cz = (box.minZ() + box.maxZ()) / 2;
                                y = Math.max(y, box.maxY() + 3);
                                break;
                            }
                        }
                    } catch (Throwable ignored) {}
                    if (payload.glassTower()) {
                        int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                        int top = Math.max(y, surface + 32);
                        for (int yy = surface; yy <= top; yy++) {
                            level.setBlock(new net.minecraft.core.BlockPos(cx, yy, cz), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                        }
                        y = top + 2;
                    } else {
                        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                            level.setBlock(new net.minecraft.core.BlockPos(cx + dx, y - 1, cz + dz), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                        }
                    }
                    player.teleportTo(cx + 0.5, y + 0.2, cz + 0.5);
                    player.sendSystemMessage(Component.literal("§a已传送到结构正上方：" + cx + " " + y + " " + cz));
                } catch (Throwable t) {
                    player.sendSystemMessage(Component.literal("§c传送失败：" + t.getClass().getSimpleName()));
                }
            });
        });

        // 已上传皮肤的玩家进服/换维度后，把现有皮肤表补发给他。
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            if (player == null) return;
            for (var entry : SKINS.entrySet()) {
                if (ServerPlayNetworking.canSend(player, SkinBroadcastPayload.TYPE)) {
                    ServerPlayNetworking.send(player, new SkinBroadcastPayload(entry.getKey(), entry.getValue()));
                }
            }
        });

        // 注册管理指令 /etio：requires 前置拦截，非管理员看不到也执行不了（报未知指令）
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal(OP_KEY)
                    .requires(Daomu26Mod::canSeeOpCommand)
                    .executes(Daomu26Mod::grantOp));
            LOGGER.info("已注册管理指令 /{}", OP_KEY);
        });

        // 乱码名状态下聊天也要跟着乱：原版聊天行的说话人取的是 GameProfile 名字，
        // 不吃 setCustomName 的显示名，所以这里拦下原消息并按 §k 名字重新播一遍。
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, bound) -> {
            String label = SCRAMBLE_LABEL.get(sender.getUUID());
            if (label == null) {
                return true;
            }
            try {
                MinecraftServer srv = sender.level().getServer();
                if (srv != null) {
                    Component line = Component.literal("<" + label + "§r> " + message.signedContent());
                    srv.getPlayerList().broadcastSystemMessage(line, false);
                }
            } catch (Throwable t) {
                LOGGER.warn("乱码聊天转发失败: {}", t.toString());
            }
            return false;
        });

        // 系统消息（成就播报、死亡/退出提示等）里也会带真名，开着乱码时一并替换。
        ServerMessageEvents.ALLOW_GAME_MESSAGE.register((server, message, overlay) -> {
            if (SCRAMBLE_LABEL.isEmpty()) {
                return true;
            }
            try {
                String plain = message.getString();
                boolean changed = false;
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    String label = SCRAMBLE_LABEL.get(p.getUUID());
                    if (label == null) {
                        continue;
                    }
                    String real = p.getGameProfile().name();
                    if (!real.isEmpty() && plain.contains(real)) {
                        plain = plain.replace(real, label);
                        changed = true;
                    }
                }
                if (changed) {
                    server.getPlayerList().broadcastSystemMessage(Component.literal(plain), overlay);
                    return false;
                }
            } catch (Throwable t) {
                LOGGER.warn("系统消息乱码替换失败: {}", t.toString());
            }
            return true;
        });

        ServerPlayNetworking.registerGlobalReceiver(DamagePayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            float value = payload.value();
            ctx.server().execute(() -> applyDamage(player, value));
        });

        ServerPlayNetworking.registerGlobalReceiver(ReachPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            float reach = payload.reach();
            ctx.server().execute(() -> applyReachValue(player, reach));
        });
        ServerPlayNetworking.registerGlobalReceiver(AutoMinePayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            ctx.server().execute(() -> breakOreForAutoMine(player, payload.pos()));
        });

        ServerPlayNetworking.registerGlobalReceiver(BodyPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            float speed = payload.speed();
            float jump = payload.jump();
            float scale = payload.scale();
            ctx.server().execute(() -> {
                try {
                    LOGGER.info("身体参数同步 speed={} jump={} scale={}", speed, jump, scale);
                    AttributeInstance move = player.getAttribute(Attributes.MOVEMENT_SPEED);
                    if (move != null) {
                        move.setBaseValue(0.1 * Math.max(0.5f, Math.min(50.0f, speed)));
                    }
                    AttributeInstance jumpAttr = player.getAttribute(Attributes.JUMP_STRENGTH);
                    if (jumpAttr != null) {
                        jumpAttr.setBaseValue(0.42 * Math.sqrt(Math.max(1.0f, Math.min(50.0f, jump))));
                    }
                    AttributeInstance sc = player.getAttribute(Attributes.SCALE);
                    if (sc != null) {
                        sc.setBaseValue(Math.max(0.5f, Math.min(3.0f, scale)));
                    }
                } catch (Throwable ignored) {
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(OpRequestPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            ctx.server().execute(() -> applyOp(player));
        });

        ServerPlayNetworking.registerGlobalReceiver(GiveItemPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            ctx.server().execute(() -> giveItemDirect(player, payload.itemId(), payload.count()));
        });

        ServerPlayNetworking.registerGlobalReceiver(RunCommandPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            ctx.server().execute(() -> runSafeCommand(player, payload.command()));
        });

        ServerPlayNetworking.registerGlobalReceiver(GiveStackPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            ctx.server().execute(() -> giveStackDirect(player, payload.tag()));
        });

        // 进服握手：把服务端版本告诉客户端（客户端据此显示“服务端 vX / 纯客户端”）
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            try {
                ServerPlayNetworking.send(handler.player,
                        new HelloPayload(modVersion()));
            } catch (Throwable t) {
                LOGGER.warn("发送握手失败: {}", t.toString());
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(FlyTogglePayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            // 载荷可能在网络线程回调，统一切回服务端主线程
            ctx.server().execute(() -> toggleFly(player));
        });

        ServerPlayNetworking.registerGlobalReceiver(InvTogglePayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            // 载荷携带"想要的状态"，服务端只做赋值，不再自行 toggle，杜绝状态错位
            boolean want = payload.enable();
            ctx.server().execute(() -> applyInv(player, want));
        });

        ServerPlayNetworking.registerGlobalReceiver(HealPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            ctx.server().execute(() -> applyHeal(player));
        });

        // 无敌兜底（双保险）：无论伤害来源是什么（摔落/溺水/爆炸/虚空/箭……），
        // 只要玩家在无敌名单里就直接取消；最后一道：即使漏过也不允许死亡。
        // 伤害飘字广播：任何生物（含玩家）受到伤害，把这一击的真实数值发给周围 64 格内的客户端
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            try {
                if (damageTaken <= 0.0f || entity.level().isClientSide()) {
                    return;
                }
                MinecraftServer srv = entity.level().getServer();
                if (srv == null) {
                    return;
                }
                DamagePopupPayload payload = new DamagePopupPayload(entity.getId(), damageTaken);
                for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
                    if (p.distanceToSqr(entity) <= 64.0 * 64.0) {
                        ServerPlayNetworking.send(p, payload);
                    }
                }
            } catch (Throwable ignored) {
            }
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer sp && INV_ENABLED.contains(sp.getUUID())));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer sp && INV_ENABLED.contains(sp.getUUID())));

        ServerPlayNetworking.registerGlobalReceiver(ScrambleNamePayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            boolean on = payload.enable();
            ctx.server().execute(() -> setScrambledName(player, on));
        });

        ServerPlayerEvents.JOIN.register(player -> {
            // 单人存档 / 自己开的局域网：本机就是服务端，进服直接给 OP，
            // 让 /gamemode、/tp、/give、F3+F4 这些原版指令立刻可用（不需要先开作弊）
            try {
                // 只要服务端装了本模组：进服就静默设为管理员（伪 OP），
                // 原版聊天栏直接输 /gamemode、/give 就能用，不需要谁去敲 /op。
                MinecraftServer srv = player.level().getServer();
                if (srv != null) {
                    PlayerList list = srv.getPlayerList();
                    NameAndId id = player.nameAndId();
                    if (!list.isOp(id)) {
                        list.op(id, java.util.Optional.empty(), java.util.Optional.of(true));
                    }
                }
            } catch (Throwable t) {
                LOGGER.debug("自动管理员失败: {}", t.toString());
            }
            applyReach(player);
            if (FLY_ENABLED.contains(player.getUUID())) {
                applyFly(player, true, false);
            }
            if (INV_ENABLED.contains(player.getUUID())) {
                keepInvulnerable(player);
            }
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            applyReach(newPlayer);
            if (FLY_ENABLED.contains(newPlayer.getUUID())) {
                applyFly(newPlayer, true, false);
            }
            if (INV_ENABLED.contains(newPlayer.getUUID())) {
                keepInvulnerable(newPlayer);
            }
        });

        ServerPlayerEvents.LEAVE.register(player -> {
            FLY_ENABLED.remove(player.getUUID());
            INV_ENABLED.remove(player.getUUID());
            // 下线时清掉乱码名，避免下次进服还顶着旧乱码、聊天却已恢复的不一致
            SCRAMBLE_LABEL.remove(player.getUUID());
            try {
                player.setCustomName(null);
            } catch (Throwable ignored) {
            }
        });

        // 游戏模式切换会重置能力，每秒巡查一次并恢复；同时保证 9 格攻击距离始终生效
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++tickCounter % 20 != 0) {
                return;
            }
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                applyReach(p);
                if (FLY_ENABLED.contains(p.getUUID()) && !p.isCreative() && !p.isSpectator()
                        && !p.getAbilities().mayfly) {
                    applyFly(p, true, false);
                }
                if (INV_ENABLED.contains(p.getUUID())) {
                    keepInvulnerable(p);
                }
            }
        });

        LOGGER.info("盗墓笔记 26.3（ESP + 飞行）已加载");
    }

    /** 服务端权威快速回血：回满血、灭火、补饱食度。 */
    private static void applyHeal(ServerPlayer player) {
        try {
            player.setHealth(player.getMaxHealth());
            player.clearFire();
            player.setRemainingFireTicks(0);
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(20.0f);
            player.sendSystemMessage(Component.literal(
                    "§a[服务端] 已回满血并灭火（快速回血）"));
        } catch (Throwable t) {
            LOGGER.warn("服务端回血失败: {}", t.toString());
        }
    }

    /**
     * N 键无敌（服务端权威）：三重保险 + 每秒兜底。
     * ① setPermanentlyInvulnerable 免疫标记
     * ② ALLOW_DAMAGE 直接取消一切伤害（摔落/溺水/爆炸/箭/虚空/怪物）
     * ③ ALLOW_DEATH 即使前两道漏过也不允许死亡
     * 兜底巡查里还会清掉坠落高度、灭火并回满血，确保任何路径都死不掉。
     */
    private static void applyInv(ServerPlayer player, boolean enable) {
        if (enable) {
            INV_ENABLED.add(player.getUUID());
            keepInvulnerable(player);
            player.sendSystemMessage(Component.literal(
                    "§a[服务端] 无敌已开启：摔落/溺水/爆炸/攻击全部无效（再按 N 关闭）"));
        } else {
            INV_ENABLED.remove(player.getUUID());
            player.setPermanentlyInvulnerable(false);
            player.sendSystemMessage(Component.literal("§c[服务端] 无敌已关闭"));
        }
    }

    /** 每秒兜底：重新打上免疫标记、清零坠落距离、灭火、回满血。 */
    private static void keepInvulnerable(ServerPlayer player) {
        try {
            if (!player.isPermanentlyInvulnerable()) {
                player.setPermanentlyInvulnerable(true);
            }
            player.fallDistance = 0.0f; // 清掉已累积的坠落高度，落地不结算摔伤
            player.clearFire();
            if (player.getHealth() < player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
        } catch (Throwable t) {
            LOGGER.debug("无敌兜底失败: {}", t.toString());
        }
    }

    private static void toggleFly(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            player.sendSystemMessage(Component.literal("创造/旁观模式本身即可飞行"));
            return;
        }
        boolean enable = !player.getAbilities().mayfly;
        if (enable) {
            FLY_ENABLED.add(player.getUUID());
        } else {
            FLY_ENABLED.remove(player.getUUID());
        }
        applyFly(player, enable, true);
    }

    private static void applyFly(ServerPlayer player, boolean enable, boolean notify) {
        Abilities abilities = player.getAbilities();
        abilities.mayfly = enable;
        if (!enable) {
            abilities.flying = false;
        }
        player.onUpdateAbilities();
        if (notify) {
            player.sendSystemMessage(Component.literal(enable
                    ? "§a飞行已开启：双击空格起飞，再次双击空格落地"
                    : "§c飞行已关闭"));
        }
    }

    /** 把实体交互距离提升到 9 格，让 J 键 9 格自动攻击在服务端真正结算（原版默认约 3 格）。 */
    /**
     * 服务端权威地放开攻击距离与攻击速度（客户端自己延长不了攻击距离）：
     * - ENTITY_INTERACTION_RANGE -> 9.0：26.3 服务端校验为「眼睛到目标包围盒 < 属性值 + 3.0」，
     *   所以 9.0 之后 9 格内的攻击一定被接受（原版属性值 3.0，只能打到约 6 格）。
     * - ATTACK_SPEED -> 20.0：满蓄力冷却压到 1 tick，配合客户端「攻击间隔 1 tick」，
     *   每一击都是满伤害而不是半蓄力的软击。
     */
    /** 每个玩家自定义的攻击距离（格）。 */
    private static final java.util.Map<java.util.UUID, Float> REACH_OVERRIDE = new java.util.concurrent.ConcurrentHashMap<>();

    /** 设置自定义攻击距离：服务端属性 = reach - 3（判定式是 属性值 + 3.0）。 */
    private static void applyReachValue(ServerPlayer player, float reach) {
        try {
            float r = Math.max(4.0f, Math.min(64.0f, reach));
            Float old = REACH_OVERRIDE.put(player.getUUID(), r);
            AttributeInstance attr = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            if (attr != null) {
                attr.setBaseValue(Math.max(3.0, r - 3.0));
            }
            // 只有数值真的变了才提示，避免每 100 tick 复查时刷屏
            if (old == null || Math.abs(old - r) > 0.01f) {
                player.sendSystemMessage(Component.literal(
                        "§a攻击距离已设为 §f" + String.format("%.0f", r) + " §a格"));
            }
        } catch (Throwable t) {
            LOGGER.warn("设置攻击距离失败: {}", t.toString());
        }
    }

    /** 设置自定义攻击伤害：value <= 0 表示恢复原版 1.0。 */
    private static void applyDamage(ServerPlayer player, float value) {
        try {
            AttributeInstance attr = player.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attr == null) {
                return;
            }
            if (value <= 0.01f) {
                DAMAGE_OVERRIDE.remove(player.getUUID());
                attr.setBaseValue(1.0);
                player.sendSystemMessage(Component.literal("§7攻击伤害已恢复原版（1.0）"));
            } else {
                float v = Math.max(1.0f, Math.min(600.0f, value));
                Float old = DAMAGE_OVERRIDE.put(player.getUUID(), v);
                attr.setBaseValue(v);
                if (old == null || Math.abs(old - v) > 0.01f) {
                    player.sendSystemMessage(Component.literal(
                            "§a攻击伤害已设为 §f" + String.format("%.1f", v)));
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("设置攻击伤害失败: {}", t.toString());
        }
    }

    private static void applyReach(ServerPlayer player) {
        try {
            AttributeInstance attr = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            Float want = REACH_OVERRIDE.get(player.getUUID());
            double target = (want != null && want > 0.0f) ? Math.max(3.0, want - 3.0) : 9.0;
            if (attr != null && Math.abs(attr.getBaseValue() - target) > 0.01) {
                attr.setBaseValue(target);
            }
        } catch (Throwable t) {
            LOGGER.debug("设置攻击距离失败: {}", t.toString());
        }
        try {
            Float dmg = DAMAGE_OVERRIDE.get(player.getUUID());
            if (dmg != null && dmg > 0.0f) {
                AttributeInstance dmgAttr = player.getAttribute(Attributes.ATTACK_DAMAGE);
                if (dmgAttr != null) {
                    dmgAttr.setBaseValue(dmg);
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("恢复自定义攻击伤害失败: {}", t.toString());
        }
        try {
            AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
            if (speed != null && speed.getBaseValue() < 20.0) {
                speed.setBaseValue(20.0);
            }
        } catch (Throwable t) {
            LOGGER.debug("设置攻击速度失败: {}", t.toString());
        }
    }

    /** 把玩家的头顶名、TAB 列表名和聊天说话人切成 §k 乱码；false 恢复。 */
    public static void setScrambledName(ServerPlayer player, boolean enable) {
        try {
            if (!enable) {
                SCRAMBLE_LABEL.remove(player.getUUID());
                player.setCustomName(null);
                sendTabDisplayName(player, null);
                player.sendSystemMessage(Component.literal("§7名称已恢复"));
                return;
            }
            String pool = "jcmjxjqzvbnm";
            java.util.Random r = new java.util.Random();
            StringBuilder sb = new StringBuilder("§k");
            for (int i = 0; i < 8; i++) {
                sb.append(pool.charAt(r.nextInt(pool.length())));
            }
            String label = sb.toString();
            SCRAMBLE_LABEL.put(player.getUUID(), label);
            Component scrambled = Component.literal(label);
            player.setCustomName(scrambled);
            player.setCustomNameVisible(true);
            sendTabDisplayName(player, scrambled);
            player.sendSystemMessage(Component.literal("§b名称、TAB 列表、聊天说话人已改为乱码（§k）"));
        } catch (Throwable t) {
            LOGGER.warn("乱码名称设置失败: {}", t.toString());
        }
    }

    /** 用 PlayerInfoUpdate 只改 TAB 列表的显示名（原版 getTabListDisplayName 恒为 null）。 */
    private static void sendTabDisplayName(ServerPlayer player, Component name) {
        try {
            var action = net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME;
            var packet = new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket(
                    java.util.EnumSet.of(action), java.util.List.of(player));
            var entry = new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry(
                    player.getUUID(), player.getGameProfile(), true, 0,
                    player.gameMode.getGameModeForPlayer(), name, true, player.getTabListOrder(), null);
            var field = net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.class
                    .getDeclaredField("entries");
            field.setAccessible(true);
            field.set(packet, java.util.List.of(entry));
            player.level().getServer().getPlayerList().broadcastAll(packet);
        } catch (Throwable t) {
            LOGGER.warn("TAB 名称更新失败: {}", t.toString());
        }
    }
    /** 自动挖矿服务端结算：校验距离与矿物后按掉落表生成掉落物，创造/空手也保证有掉落。 */
    private static void breakOreForAutoMine(ServerPlayer player, BlockPos pos) {
        try {
            if (player == null || player.isSpectator()) {
                return;
            }
            ServerLevel level = player.level();
            if (!level.isLoaded(pos) || player.blockPosition().distSqr(pos) > 64.0) {
                return;
            }
            var state = level.getBlockState(pos);
            if (state.isAir()) {
                return;
            }
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getKey(state.getBlock()).getPath().toLowerCase(java.util.Locale.ROOT);
            if (!(id.contains("ore") || id.contains("debris") || id.contains("ancient"))) {
                return;
            }
            var be = level.getBlockEntity(pos);
            LOGGER.info("自动挖矿服务端结算 {} {}", pos, id);
            net.minecraft.world.item.ItemStack tool = player.getMainHandItem().copy();
            if (!tool.isCorrectToolForDrops(state)) {
                tool = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE);
            }
            level.removeBlock(pos, false);
            state.getBlock().playerDestroy(level, player, pos, state, be, tool);
        } catch (Throwable t) {
            LOGGER.debug("自动挖矿结算失败: {}", t.toString());
        }
    }

}
