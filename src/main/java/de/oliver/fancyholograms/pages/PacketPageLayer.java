package de.oliver.fancyholograms.pages;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.api.hologram.HologramPages;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Click boxes (interaction entities) and page icons (dropped items without gravity, that the game spins and bobs by
 * itself) of paged holograms, sent by packets with packetevents. An entity keeps the same id for every player: each
 * player's game has its own copy, and sending it again under the same id replaces it.
 */
public final class PacketPageLayer implements PageLayer {

    // Entity metadata (26.3): entity, item, interaction
    private static final int NO_GRAVITY = 5;
    private static final int ITEM = 8;
    private static final int BOX_WIDTH = 8;
    private static final int BOX_HEIGHT = 9;
    private static final int BOX_RESPONSIVE = 10;

    private record Ids(int box, UUID boxUuid, int icon, UUID iconUuid) {
    }

    private record Shown(boolean box, boolean icon) {
    }

    private final Map<String, Ids> ids = new ConcurrentHashMap<>();
    private final Map<Integer, String> boxes = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Shown>> shown = new ConcurrentHashMap<>();
    private final PacketListenerCommon listener;

    public PacketPageLayer() {
        listener = PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract(PacketListenerPriority.NORMAL) {
            @Override
            public void onPacketReceive(PacketReceiveEvent event) {
                receive(event);
            }
        });
    }

    private void receive(PacketReceiveEvent event) {
        int entity;
        boolean left;
        if (event.getPacketType() == PacketType.Play.Client.ATTACK) {
            // since 26.1 a left click on an entity has its own packet
            entity = new WrapperPlayClientAttack(event).getEntityId();
            left = true;
        } else if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
            entity = packet.getEntityId();
            left = packet.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK;
            if (!left && packet.getHand() != InteractionHand.MAIN_HAND) {
                // only the main hand counts; the other hand's packet is stopped too
                if (boxes.containsKey(entity)) {
                    event.setCancelled(true);
                }
                return;
            }
        } else {
            return;
        }
        String name = boxes.get(entity);
        if (name == null) {
            return;
        }
        // the server does not know this entity: the packet stops here
        event.setCancelled(true);
        UUID uuid = event.getUser().getUUID();
        FancyHolograms plugin = FancyHolograms.get();
        if (uuid == null || plugin == null || plugin.getHologramThread().isShutdown()) {
            return;
        }
        boolean l = left;
        plugin.getHologramThread().submit(() -> {
            Player player = Bukkit.getPlayer(uuid);
            Hologram hologram = plugin.getHologramsManager().getHologram(name).orElse(null);
            if (player != null && hologram != null) {
                PageActions.click(player, hologram, l);
            }
        });
    }

    @Override
    public void show(@NotNull Player player, @NotNull Hologram hologram) {
        if (!(hologram.getData() instanceof TextHologramData data) || !data.hasInteractivePages()) {
            hide(player, hologram);
            return;
        }
        var config = FancyHolograms.get().getFhConfiguration();
        int page = Math.min(HologramPages.get(hologram.getName(), player.getUniqueId()), data.getPageCount() - 1);
        PageGeometry g = PageGeometry.of(data, page, config.getPagesIconHeight(), config.getPagesBoxMinWidth(), config.getPagesBoxMaxWidth());
        Ids id = ids.computeIfAbsent(hologram.getName(), n -> new Ids(SpigotReflectionUtil.generateEntityId(), UUID.randomUUID(),
                SpigotReflectionUtil.generateEntityId(), UUID.randomUUID()));
        Shown before = shown.getOrDefault(player.getUniqueId(), Map.of()).get(hologram.getName());
        double x = data.getLocation().getX() + data.getTranslation().x;
        double z = data.getLocation().getZ() + data.getTranslation().z;
        List<PacketWrapper<?>> packets = new ArrayList<>(5);

        boolean box = !data.getPageClickLeft(page).isEmpty() || !data.getPageClickRight(page).isEmpty();
        if (box) {
            boxes.put(id.box(), hologram.getName());
            packets.add(new WrapperPlayServerSpawnEntity(id.box(), Optional.of(id.boxUuid()), EntityTypes.INTERACTION,
                    new Vector3d(x, g.boxBottom(), z), 0f, 0f, 0f, 0, Optional.empty()));
            packets.add(new WrapperPlayServerEntityMetadata(id.box(), List.of(
                    new EntityData<>(BOX_WIDTH, EntityDataTypes.FLOAT, (float) g.boxWidth()),
                    new EntityData<>(BOX_HEIGHT, EntityDataTypes.FLOAT, (float) g.boxHeight()),
                    new EntityData<>(BOX_RESPONSIVE, EntityDataTypes.BOOLEAN, true))));
        }
        Material icon = data.getPageIcon(page) == null ? null : Material.matchMaterial(data.getPageIcon(page));
        if (icon != null && icon.isItem() && !icon.isAir()) {
            packets.add(new WrapperPlayServerSpawnEntity(id.icon(), Optional.of(id.iconUuid()), EntityTypes.ITEM,
                    new Vector3d(x, g.iconFeet(), z), 0f, 0f, 0f, 0, Optional.of(new Vector3d(0, 0, 0))));
            packets.add(new WrapperPlayServerEntityMetadata(id.icon(), List.of(
                    new EntityData<>(NO_GRAVITY, EntityDataTypes.BOOLEAN, true),
                    new EntityData<>(ITEM, EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(new ItemStack(icon))))));
        } else {
            icon = null;
        }
        List<Integer> gone = new ArrayList<>(2);
        if (before != null && before.box() && !box) {
            gone.add(id.box());
        }
        if (before != null && before.icon() && icon == null) {
            gone.add(id.icon());
        }
        if (!gone.isEmpty()) {
            packets.add(new WrapperPlayServerDestroyEntities(gone.stream().mapToInt(Integer::intValue).toArray()));
        }
        send(player, packets);
        if (box || icon != null) {
            shown.computeIfAbsent(player.getUniqueId(), u -> new ConcurrentHashMap<>()).put(hologram.getName(), new Shown(box, icon != null));
        } else {
            forget(player.getUniqueId(), hologram.getName());
        }
    }

    @Override
    public void hide(@NotNull Player player, @NotNull Hologram hologram) {
        Shown before = forget(player.getUniqueId(), hologram.getName());
        Ids id = ids.get(hologram.getName());
        if (before == null || id == null) {
            return;
        }
        List<Integer> gone = new ArrayList<>(2);
        if (before.box()) {
            gone.add(id.box());
        }
        if (before.icon()) {
            gone.add(id.icon());
        }
        if (!gone.isEmpty()) {
            send(player, List.of(new WrapperPlayServerDestroyEntities(gone.stream().mapToInt(Integer::intValue).toArray())));
        }
    }

    private Shown forget(UUID player, String hologram) {
        Map<String, Shown> map = shown.get(player);
        if (map == null) {
            return null;
        }
        Shown before = map.remove(hologram);
        if (map.isEmpty()) {
            shown.remove(player, map);
        }
        return before;
    }

    @Override
    public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(listener);
    }

    private static void send(Player player, List<PacketWrapper<?>> packets) {
        if (packets.isEmpty()) {
            return;
        }
        try {
            var user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null) {
                return;
            }
            for (PacketWrapper<?> packet : packets) {
                user.writePacketSilently(packet);
            }
            user.flushPackets();
        } catch (RuntimeException ignored) {
            // player leaving
        }
    }
}
