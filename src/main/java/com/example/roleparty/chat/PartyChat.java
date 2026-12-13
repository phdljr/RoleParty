package com.example.roleparty.chat;

import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.util.Msg;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 파티 채팅
 *  - 파티 채팅 모드가 켜져 있으면 일반 채팅이 파티 채팅으로 가고, 맨 앞에 ! 를 붙이면 전체 채팅
 *  - 전체 채팅에도 보낸 사람의 파티 표식 [A] 을 붙여 준다
 * 콘솔(서버 로그)에는 파티 채팅도 기록된다. 명령어는 {@link PartyChatCommand}.
 */
public final class PartyChat implements Listener {

    private final PartyManager parties;
    /** 파티 채팅 모드인 플레이어 (채팅 이벤트가 비동기라 스레드 안전 Set) */
    private final Set<UUID> partyMode = ConcurrentHashMap.newKeySet();

    public PartyChat(PartyManager parties) {
        this.parties = parties;
    }

    public boolean isPartyMode(Player player) {
        return partyMode.contains(player.getUniqueId());
    }

    /** 파티 채팅 모드 전환. @return 켜졌으면 true */
    public boolean toggleMode(Player player) {
        if (partyMode.remove(player.getUniqueId())) return false;
        partyMode.add(player.getUniqueId());
        return true;
    }

    /** 파티원에게만 전송 (메인 스레드) */
    public void sendToParty(Player sender, Party party, Component message) {
        Component line = partyRenderer(party).render(sender, sender.displayName(), message, sender);
        for (Player p : party.onlineMembers()) p.sendMessage(line);
        Bukkit.getConsoleSender().sendMessage(
                Msg.mm("<gray>(파티 <letter>)</gray> ", Msg.p("letter", party.letter())).append(line));
    }

    // ------------------------------------------------------------------ 채팅 이벤트

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        Player sender = e.getPlayer();
        Party party = parties.get(sender);
        if (party == null) return;

        if (partyMode.contains(sender.getUniqueId())) {
            String plain = PlainTextComponentSerializer.plainText().serialize(e.message());
            if (!plain.startsWith("!")) {
                // 파티원(+콘솔)만 보도록 받는 사람 제한
                e.viewers().removeIf(a -> a instanceof Player v && !party.isMember(v.getUniqueId()));
                e.renderer(partyRenderer(party));
                return;
            }
            // 파티 채팅 모드에서 ! 로 시작하면 전체 채팅
            e.message(Component.text(plain.substring(1).stripLeading()));
        }
        e.renderer(publicRenderer(party));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        partyMode.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ 형식

    /** 파티 채팅: [파티] 이름: 메시지 (파티 색) */
    private static ChatRenderer partyRenderer(Party party) {
        return (source, displayName, message, viewer) -> Msg.mm(
                party.paint("[파티]") + " <white><name></white><gray>: </gray><msg>",
                Msg.p("name", source.getName()), Msg.pc("msg", message.colorIfAbsent(party.color())));
    }

    /** 전체 채팅: [A] 이름: 메시지 */
    private static ChatRenderer publicRenderer(Party party) {
        return (source, displayName, message, viewer) -> Msg.mm(
                party.tagMini() + " " + party.paint("<name>") + "<gray>: </gray><msg>",
                Msg.p("name", source.getName()), Msg.pc("msg", message));
    }
}
