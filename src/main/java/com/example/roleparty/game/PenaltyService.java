package com.example.roleparty.game;

import com.example.roleparty.config.Settings;
import com.example.roleparty.party.Party;
import com.example.roleparty.util.Msg;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 역할 밖 행동 페널티.
 *  - whole-party 가 켜져 있으면 위반한 사람의 파티원 전체(접속 중, 살아 있는 사람)가 피해를 입는다
 *  - 쿨타임 안의 중복 위반은 무시 (파티 전체 모드에서는 파티 단위)
 *  - can-kill 이 꺼져 있으면 min-health 아래로는 깎지 않음
 */
public final class PenaltyService {

    private final Settings settings;
    /** 쿨타임 기준 (파티 전체 모드: "party:<id>", 아니면 플레이어 UUID 문자열) → 마지막 페널티 시각 */
    private final Map<String, Long> lastPenalty = new HashMap<>();

    public PenaltyService(Settings settings) {
        this.settings = settings;
    }

    /**
     * @param party 위반한 사람의 파티 (없으면 본인만)
     */
    public void penalize(Player violator, Party party, Role required, Set<Role> current) {
        boolean wholeParty = party != null && settings.penaltyWholeParty();
        String key = wholeParty ? "party:" + party.id() : violator.getUniqueId().toString();
        long now = System.currentTimeMillis();
        Long last = lastPenalty.get(key);
        if (last != null && now - last < settings.penaltyCooldownMs()) return;
        lastPenalty.put(key, now);

        List<Player> targets = wholeParty ? party.onlineMembers() : List.of(violator);
        for (Player target : targets) {
            if (target.isDead()) continue;
            damage(target);
            target.playSound(target.getLocation(), Sound.ENTITY_PLAYER_HURT, 1f, 1f);
            if (target.equals(violator)) {
                target.sendActionBar(Msg.mm("<red>✖ 역할 위반!" + (wholeParty ? " <dark_red>(파티 전체 페널티)" : "")
                                + "</red> <gray>이 행동은 <role> 담당 · 내 역할: <mine>",
                        Msg.pm("role", required.mini()), Msg.pm("mine", Msg.roles(current))));
            } else {
                target.sendActionBar(Msg.mm("<red>✖ 파티 페널티!</red> <gray><name>님이 <role> 담당 행동을 했습니다",
                        Msg.p("name", violator.getName()), Msg.pm("role", required.mini())));
            }
        }
    }

    private void damage(Player p) {
        // 사망 허용이면 0 까지, 아니면 min-health 아래로는 깎지 않음
        double floor = settings.penaltyCanKill() ? 0 : settings.penaltyMinHealth();
        double health = p.getHealth();
        if (health <= floor) return;
        double next = Math.max(floor, health - settings.penaltyDamage());
        p.setHealth(next);
        if (next > 0) {
            p.playHurtAnimation(0f);
        } else {
            Msg.broadcast("<red><name>님이 역할 위반 페널티로 쓰러졌습니다.", Msg.p("name", p.getName()));
        }
    }

    public void reset() {
        lastPenalty.clear();
    }
}
