package locator.tab_worlds;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import java.io.*;
import java.nio.file.Path;
import java.util.*;

@Mod(Tab_worlds.MODID)
public class Tab_worlds {
    public static final String MODID = "tab_worlds";
    private static final Set<UUID> disabledPlayers = new HashSet<>();
    private static final Gson GSON = new Gson();
    private static Path saveFile;

    public Tab_worlds(ModContainer modContainer) {
        NeoForge.EVENT_BUS.register(this);
        saveFile = FMLPaths.GAMEDIR.get().resolve("config").resolve("tab_worlds_disabled.json");

        // Прямое указание типа конфига, чтобы избежать конфликта имен
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, locator.tab_worlds.ModConfig.SPEC);
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        loadDisabledPlayers();
    }

    private void forceRefresh(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        player.getServer().execute(player::refreshTabListName);
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            forceRefresh(player);
        }
    }

    private int parseHex(String hex) {
        try {
            return Integer.parseInt(hex.replace("#", ""), 16);
        } catch (Exception e) {
            return 0xFFFFFF;
        }
    }

    private int interpolate(int c1, int c2, float ratio) {
        int r = (int) Mth.lerp(ratio, (c1 >> 16) & 0xFF, (c2 >> 16) & 0xFF);
        int g = (int) Mth.lerp(ratio, (c1 >> 8) & 0xFF, (c2 >> 8) & 0xFF);
        int b = (int) Mth.lerp(ratio, c1 & 0xFF, c2 & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    @SubscribeEvent
    public void onTabListName(PlayerEvent.TabListNameFormat event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        if (disabledPlayers.contains(player.getUUID())) {
            event.setDisplayName(player.getName().copy().withStyle(s -> s.withColor(0xFFFFFF)));
            return;
        }

        ResourceKey<Level> dim = player.level().dimension();
        String sColor, eColor, iconChar;

        if (dim.equals(Level.NETHER)) {
            sColor = locator.tab_worlds.ModConfig.NETHER_COLOR_START.get();
            eColor = locator.tab_worlds.ModConfig.NETHER_COLOR_END.get();
            iconChar = "\uE002";
        } else if (dim.equals(Level.END)) {
            sColor = locator.tab_worlds.ModConfig.END_COLOR_START.get();
            eColor = locator.tab_worlds.ModConfig.END_COLOR_END.get();
            iconChar = "\uE003";
        } else if (dim.equals(Level.OVERWORLD)) {
            sColor = locator.tab_worlds.ModConfig.OVERWORLD_COLOR_START.get();
            eColor = locator.tab_worlds.ModConfig.OVERWORLD_COLOR_END.get();
            iconChar = "\uE001";
        } else {
            event.setDisplayName(player.getName().copy().withStyle(s -> s.withColor(0xFFFFFF)));
            return;
        }

        MutableComponent finalName = Component.empty();

        if (locator.tab_worlds.ModConfig.SHOW_ICONS.get()) {
            finalName.append(Component.literal(iconChar)
                            .withStyle(Style.EMPTY.withFont(ResourceLocation.fromNamespaceAndPath(MODID, "default"))))
                    .append(" ");
        }

        String nameStr = player.getName().getString();
        int color1 = parseHex(sColor);
        int color2 = parseHex(eColor);

        for (int i = 0; i < nameStr.length(); i++) {
            float ratio = nameStr.length() > 1 ? (float) i / (nameStr.length() - 1) : 0;
            int color = interpolate(color1, color2, ratio);
            finalName.append(Component.literal(String.valueOf(nameStr.charAt(i)))
                    .withStyle(style -> style.withColor(color).withFont(Style.DEFAULT_FONT)));
        }

        event.setDisplayName(finalName);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("tabworlds")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("disable")
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                            disabledPlayers.add(target.getUUID());
                                            saveDisabledPlayers();
                                            forceRefresh(target);
                                            ctx.getSource().sendSuccess(() -> Component.literal("§c[TabWorlds] Display is turned off for " + target.getScoreboardName()), true);
                                            return 1;
                                        })
                                )
                                .then(Commands.literal("enable")
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                            disabledPlayers.remove(target.getUUID());
                                            saveDisabledPlayers();
                                            forceRefresh(target);
                                            ctx.getSource().sendSuccess(() -> Component.literal("§a[TabWorlds] Display is turned on for " + target.getScoreboardName()), true);
                                            return 1;
                                        })
                                )
                        )
        );
    }

    private void loadDisabledPlayers() {
        File file = saveFile.toFile();
        if (!file.exists()) return;
        try (Reader r = new FileReader(file)) {
            // Использование полного пути к системному Type для GSON
            java.lang.reflect.Type type = new TypeToken<Set<String>>(){}.getType();
            Set<String> uuids = GSON.fromJson(r, type);
            if (uuids != null) {
                disabledPlayers.clear();
                for (String s : uuids) disabledPlayers.add(UUID.fromString(s));
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void saveDisabledPlayers() {
        try (Writer w = new FileWriter(saveFile.toFile())) {
            Set<String> s = new HashSet<>();
            for (UUID u : disabledPlayers) s.add(u.toString());
            GSON.toJson(s, w);
        } catch (Exception e) { e.printStackTrace(); }
    }
}