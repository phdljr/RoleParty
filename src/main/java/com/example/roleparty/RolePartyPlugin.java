package com.example.roleparty;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * RoleParty - 3인 파티 역할 교대 레이스
 *  - 대기실(기본 월드)에서 파티를 짜고, 시작하면 새 야생 월드(오버월드+네더)에서 진행
 *  - 파티원은 파괴 / 설치 / 엔티티 역할을 나눠 맡고, 일정 시간마다 교대
 *  - 역할 밖 행동은 취소 + 체력 페널티
 *  - 게임마다 목표 1개를 뽑아 모든 파티에 부여, 먼저 달성한 파티 우승
 *  - 게임이 끝나면 모두 대기실로 이동하고 야생 월드는 삭제
 */
public final class RolePartyPlugin extends JavaPlugin {

    private GameManager game;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        PartyManager parties = new PartyManager(this);
        GameWorlds worlds = new GameWorlds(this);
        worlds.cleanupLeftovers();
        game = new GameManager(this, parties, worlds);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new RoleListener(game), this);
        pm.registerEvents(new GoalListener(game, parties), this);
        pm.registerEvents(new LobbyListener(game, parties), this);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register("party", "파티 만들기·초대·수락·탈퇴", new PartyCommand(parties, game));
            event.registrar().register("game", "역할 파티 게임 관리", new GameCommand(this, game, parties));
        });
    }

    @Override
    public void onDisable() {
        if (game != null) game.shutdown();
    }
}
