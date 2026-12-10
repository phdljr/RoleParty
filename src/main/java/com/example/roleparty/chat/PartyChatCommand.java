package com.example.roleparty.chat;

import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.util.Msg;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** /pc <메시지> : 파티원에게만 보냄,  /pc : 파티 채팅 모드 켜기/끄기 */
public final class PartyChatCommand implements BasicCommand {

    private final PartyManager parties;
    private final PartyChat chat;

    public PartyChatCommand(PartyManager parties, PartyChat chat) {
        this.parties = parties;
        this.chat = chat;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        if (!(source.getExecutor() instanceof Player player)) {
            Msg.send(source.getSender(), "<red>플레이어만 사용할 수 있습니다.");
            return;
        }
        Party party = parties.get(player);
        if (party == null) {
            Msg.send(player, "<red>파티에 속해 있지 않습니다. <white>/party create</white> 또는 초대를 받으세요.");
            return;
        }
        if (args.length > 0) {
            chat.sendToParty(player, party, Component.text(String.join(" ", args)));
        } else if (chat.toggleMode(player)) {
            Msg.send(player, "<yellow>파티 채팅 모드 <green>ON</green> <gray>- 일반 채팅이 파티원에게만 갑니다. 전체 채팅은 맨 앞에 <white>!</white>");
        } else {
            Msg.send(player, "<yellow>파티 채팅 모드 <red>OFF</red> <gray>- 일반 채팅은 전체에게 보입니다.");
        }
    }
}
