package com.example.roleparty;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class Party {

    private final int id;
    private final List<UUID> members = new ArrayList<>();
    private UUID leader;
    private Location spawn;

    Party(int id, UUID leader) {
        this.id = id;
        this.leader = leader;
        this.members.add(leader);
    }

    public int id() { return id; }
    public UUID leader() { return leader; }
    public List<UUID> members() { return Collections.unmodifiableList(members); }
    public int size() { return members.size(); }
    public Location spawn() { return spawn; }
    void setSpawn(Location spawn) { this.spawn = spawn; }

    void add(UUID uuid) { members.add(uuid); }

    /** 테스트용 더미 파티원 (접속하지 않는 가상 멤버) */
    private final Map<UUID, String> dummies = new HashMap<>();

    UUID addDummy(String name) {
        UUID uuid = UUID.nameUUIDFromBytes(("roleparty-dummy:" + id + ":" + name).getBytes(StandardCharsets.UTF_8));
        members.add(uuid);
        dummies.put(uuid, name);
        return uuid;
    }

    public boolean isDummy(UUID uuid) { return dummies.containsKey(uuid); }

    public String dummyName(UUID uuid) { return dummies.get(uuid); }

    public int dummyCount() { return dummies.size(); }

    void remove(UUID uuid) {
        members.remove(uuid);
        if (uuid.equals(leader)) {
            // 실제 플레이어가 아무도 없으면 더미도 함께 정리
            if (members.stream().allMatch(dummies::containsKey)) {
                members.clear();
                dummies.clear();
            } else {
                leader = members.stream().filter(m -> !dummies.containsKey(m)).findFirst().orElseThrow();
            }
        }
    }

    /** 파티 이름 = "리더이름 파티" */
    public String name() {
        String leaderName = Bukkit.getOfflinePlayer(leader).getName();
        return (leaderName != null ? leaderName : "#" + id) + " 파티";
    }

    /**
     * 교대 횟수(rotation)에 따른 이 플레이어의 역할.
     * 역할 r 은 (r + rotation) % 인원 번째 파티원이 맡는다.
     * 3명이면 1인 1역할, 인원이 적으면 한 명이 여러 역할을 맡는다.
     */
    public Set<Role> rolesOf(UUID uuid, int rotation) {
        int idx = members.indexOf(uuid);
        Set<Role> roles = EnumSet.noneOf(Role.class);
        if (idx < 0) return roles;
        int n = members.size();
        for (Role r : Role.values()) {
            if ((r.ordinal() + rotation) % n == idx) roles.add(r);
        }
        return roles;
    }

    public List<Player> onlineMembers() {
        return members.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
    }
}
