package com.example.roleparty.party;

import com.example.roleparty.config.Settings;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** 파티 생성·초대·탈퇴 관리. 결과 메시지는 호출한 쪽(명령어)에서 보낸다. */
public final class PartyManager {

    private final Settings settings;
    private final List<Party> parties = new CopyOnWriteArrayList<>();
    // 채팅 이벤트(비동기 스레드)에서도 조회하므로 ConcurrentHashMap
    private final Map<UUID, Party> byPlayer = new ConcurrentHashMap<>();
    /** 초대받은 사람 → 초대한 파티 */
    private final Map<UUID, Party> invites = new HashMap<>();
    private int nextId = 1;

    public PartyManager(Settings settings) {
        this.settings = settings;
    }

    public int maxSize() { return settings.partySize(); }

    public List<Party> parties() { return Collections.unmodifiableList(parties); }

    public Party get(Player player) { return byPlayer.get(player.getUniqueId()); }

    public Party get(UUID uuid) { return byPlayer.get(uuid); }

    public Party create(Player leader) {
        Party party = new Party(nextId++, leader.getUniqueId());
        parties.add(party);
        byPlayer.put(leader.getUniqueId(), party);
        return party;
    }

    public void invite(Party party, Player target) {
        invites.put(target.getUniqueId(), party);
    }

    /** @return 합류한 파티, 초대가 없거나 파티가 사라졌거나 가득 찼으면 null */
    public Party accept(Player player) {
        Party party = invites.remove(player.getUniqueId());
        if (party == null || !parties.contains(party) || party.size() >= maxSize()) return null;
        party.add(player.getUniqueId());
        byPlayer.put(player.getUniqueId(), party);
        return party;
    }

    /** 파티를 더미 파티원으로 최대 인원까지 채운다. @return 추가된 더미 수 */
    public int fillWithDummies(Party party) {
        int added = 0;
        while (party.size() < maxSize()) {
            party.addDummy("더미" + (party.dummyCount() + 1));
            added++;
        }
        return added;
    }

    public void leave(Player player) {
        Party party = byPlayer.remove(player.getUniqueId());
        if (party == null) return;
        party.remove(player.getUniqueId());
        if (party.size() == 0) {
            parties.remove(party);
            invites.values().removeIf(p -> p == party);
        }
    }
}
