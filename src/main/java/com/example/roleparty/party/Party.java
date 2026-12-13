package com.example.roleparty.party;

import com.example.roleparty.game.Role;
import com.example.roleparty.game.RoleAssignment;
import com.example.roleparty.util.Msg;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/** 파티 하나: 파티원 목록(더미 포함), 리더, 표식·색, 시작 지점, 역할 배정 규칙 */
public final class Party {

    /** 파티 구분 색 (생성 순서대로 돌아가며 배정) */
    private static final NamedTextColor[] PALETTE = {
            NamedTextColor.GOLD, NamedTextColor.AQUA, NamedTextColor.LIGHT_PURPLE, NamedTextColor.YELLOW,
            NamedTextColor.GREEN, NamedTextColor.BLUE, NamedTextColor.RED, NamedTextColor.DARK_AQUA,
            NamedTextColor.DARK_PURPLE, NamedTextColor.DARK_GREEN
    };

    private final int id;
    // 채팅 이벤트(비동기 스레드)에서도 읽으므로 스레드 안전 컬렉션 사용
    private final List<UUID> members = new CopyOnWriteArrayList<>();
    /** 테스트용 더미 파티원 (접속하지 않는 가상 멤버) uuid → 이름 */
    private final Map<UUID, String> dummies = new ConcurrentHashMap<>();
    private volatile UUID leader;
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
    public boolean isMember(UUID uuid) { return members.contains(uuid); }

    public Location spawn() { return spawn; }
    public void setSpawn(Location spawn) { this.spawn = spawn; }

    // ------------------------------------------------------------------ 표시

    /** 파티 이름 = "리더이름 파티" */
    public String name() {
        String leaderName = Bukkit.getOfflinePlayer(leader).getName();
        return (leaderName != null ? leaderName : "#" + id) + " 파티";
    }

    public NamedTextColor color() { return PALETTE[(id - 1) % PALETTE.length]; }

    /** 짧은 파티 표식: A, B, C ... (이름표·탭 목록용) */
    public String letter() { return String.valueOf((char) ('A' + (id - 1) % 26)); }

    /** MiniMessage 조각에 파티 색을 입힘 */
    public String paint(String inner) { return Msg.colored(color(), inner); }

    /** 예: <gold>[A]</gold> */
    public String tagMini() { return paint("[" + letter() + "]"); }

    // ------------------------------------------------------------------ 구성원

    void add(UUID uuid) { members.add(uuid); }

    UUID addDummy(String name) {
        UUID uuid = UUID.nameUUIDFromBytes(("roleparty-dummy:" + id + ":" + name).getBytes(StandardCharsets.UTF_8));
        members.add(uuid);
        dummies.put(uuid, name);
        return uuid;
    }

    public boolean isDummy(UUID uuid) { return dummies.containsKey(uuid); }
    public String dummyName(UUID uuid) { return dummies.get(uuid); }
    public int dummyCount() { return dummies.size(); }

    /** 실제 플레이어 파티원에게 파티장 넘기기. @return 넘겼으면 true */
    boolean setLeader(UUID uuid) {
        if (!members.contains(uuid) || dummies.containsKey(uuid) || uuid.equals(leader)) return false;
        leader = uuid;
        return true;
    }

    void remove(UUID uuid) {
        members.remove(uuid);
        dummies.remove(uuid);
        if (!uuid.equals(leader)) return;
        // 실제 플레이어가 아무도 없으면 더미도 함께 정리, 있으면 첫 실제 플레이어가 리더
        members.stream().filter(m -> !dummies.containsKey(m)).findFirst().ifPresentOrElse(
                next -> leader = next,
                () -> {
                    members.clear();
                    dummies.clear();
                });
    }

    public List<Player> onlineMembers() {
        return members.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
    }

    // ------------------------------------------------------------------ 역할

    /**
     * 교대 횟수(rotation)에 따른 이 파티원의 역할 (규칙은 {@link RoleAssignment}).
     * 3명이면 1인 1역할, 적으면 한 명이 여러 역할, 많으면 역할을 나눠 맡는다.
     */
    public Set<Role> rolesOf(UUID uuid, int rotation) {
        return rolesOf(uuid, rotation, m -> true, RoleAssignment.Mode.SHARE);
    }

    public Set<Role> rolesOf(UUID uuid, int rotation, Predicate<UUID> active) {
        return rolesOf(uuid, rotation, active, RoleAssignment.Mode.SHARE);
    }

    /**
     * active 인 파티원끼리만 역할을 나눈다 (접속이 끊긴 파티원의 역할을 남은 사람에게 재배정할 때).
     * active 가 아닌 파티원은 역할이 없다.
     * @param mode 3명보다 많을 때 남는 인원 처리
     */
    public Set<Role> rolesOf(UUID uuid, int rotation, Predicate<UUID> active, RoleAssignment.Mode mode) {
        List<UUID> order = members.stream().filter(active).toList();
        return RoleAssignment.roles(order.indexOf(uuid), order.size(), rotation, mode);
    }

    /** 이 역할을 맡은 파티원들 (파티원 순서대로, active 인 파티원이 없으면 빈 목록) */
    public List<UUID> holdersOf(Role role, int rotation, Predicate<UUID> active, RoleAssignment.Mode mode) {
        List<UUID> order = members.stream().filter(active).toList();
        List<UUID> holders = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            if (RoleAssignment.roles(i, order.size(), rotation, mode).contains(role)) holders.add(order.get(i));
        }
        return holders;
    }

    /** 역할이 하나도 없는 파티원들 = 지원 (SUPPORT 방식에서 3명 초과일 때) */
    public List<UUID> supporters(int rotation, Predicate<UUID> active, RoleAssignment.Mode mode) {
        List<UUID> order = members.stream().filter(active).toList();
        List<UUID> result = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            if (RoleAssignment.roles(i, order.size(), rotation, mode).isEmpty()) result.add(order.get(i));
        }
        return result;
    }
}
