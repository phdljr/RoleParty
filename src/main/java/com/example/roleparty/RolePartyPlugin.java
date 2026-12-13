package com.example.roleparty;

import com.example.roleparty.chat.PartyChat;
import com.example.roleparty.chat.PartyChatCommand;
import com.example.roleparty.command.GameCommand;
import com.example.roleparty.command.PartyCommand;
import com.example.roleparty.config.Settings;
import com.example.roleparty.game.GameManager;
import com.example.roleparty.listener.ConnectionListener;
import com.example.roleparty.listener.GoalListener;
import com.example.roleparty.listener.LobbyListener;
import com.example.roleparty.listener.PortalListener;
import com.example.roleparty.listener.RoleListener;
import com.example.roleparty.lobby.LobbyService;
import com.example.roleparty.lobby.LobbyWorld;
import com.example.roleparty.game.GameState;
import com.example.roleparty.game.PlayerStart;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.party.PartyService;
import com.example.roleparty.ui.party.PartyMenus;
import com.example.roleparty.ui.PartyDisplay;
import com.example.roleparty.ui.menu.MenuListener;
import com.example.roleparty.ui.settings.SettingsGui;
import com.example.roleparty.world.GameWorlds;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * RoleParty - 3인 파티 역할 교대 레이스
 *  - 공허 속 콜로세움 대기실에서 파티를 짜고, 시작하면 새 야생 월드(오버월드+네더)에서 진행
 *  - 파티원은 파괴 / 설치 / 엔티티 역할을 나눠 맡고, 일정 시간마다 교대
 *  - 역할 밖 행동은 취소 + 체력 페널티
 *  - 관리자가 /game start 하거나, 모든 파티장이 /party ready 하면 시작
 *  - 게임마다 목표 1개를 뽑아 모든 파티에 부여, 먼저 달성한 파티 우승
 *  - 게임 중 나가면 역할은 남은 파티원에게 재배정, 다시 들어오면 복귀 (전원이 오래 없으면 탈락)
 *  - 게임이 끝나면 모두 대기실로 이동하고 야생 월드는 삭제
 *
 * 이 클래스는 구성 요소를 만들어 연결(조립)만 한다.
 */
public final class RolePartyPlugin extends JavaPlugin {

    private GameManager game;
    private PartyDisplay display;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Settings settings = new Settings(this);
        settings.migrateLegacyLocation();   // config 를 처음 읽기 전에

        PartyManager parties = new PartyManager(settings);
        GameWorlds worlds = new GameWorlds(this, settings);
        worlds.cleanupLeftovers();
        LobbyService lobby = new LobbyService(settings, loadColosseum(settings));
        game = new GameManager(this, settings, parties, worlds, lobby);

        PlayerStart playerStart = new PlayerStart(settings, parties, game, MenuListener::refreshAll);
        display = new PartyDisplay(this, parties, game, playerStart);
        display.start();
        PartyChat chat = new PartyChat(parties);
        SettingsGui settingsGui = new SettingsGui(this, settings, game);
        PartyService partyService = new PartyService(parties,
                () -> game.state() == GameState.LOBBY, () -> {
                    MenuListener.refreshAll();
                    playerStart.check();   // 준비 안 한 파티가 해산하면 남은 파티들로 시작될 수 있음
                });
        PartyMenus partyMenus = new PartyMenus(this, partyService, chat, game, playerStart);

        registerListeners(
                new RoleListener(game),
                new GoalListener(game, parties),
                new LobbyListener(game, parties),
                new ConnectionListener(this, game, partyService),
                new PortalListener(worlds),
                chat,
                new MenuListener());

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var commands = event.registrar();
            commands.register("party", "파티 메뉴 (만들기·초대·강퇴·파티장 넘기기·나가기)",
                    new PartyCommand(partyService, partyMenus, game, playerStart));
            commands.register("game", "역할 파티 게임 관리", new GameCommand(settings, game, parties, settingsGui));
            commands.register("pc", "파티 채팅 (/pc 메시지, /pc 만 입력하면 모드 전환)", List.of("partychat"),
                    new PartyChatCommand(parties, chat));
        });
    }

    /** 콜로세움 대기실 불러오기. 사용하지 않거나 실패하면 null (기본 월드를 대기실로 사용) */
    private LobbyWorld loadColosseum(Settings settings) {
        if (!settings.colosseumLobby()) return null;
        LobbyWorld world = new LobbyWorld(this, settings.lobbyWorldName());
        return world.load() ? world : null;
    }

    private void registerListeners(Listener... listeners) {
        for (Listener listener : listeners) getServer().getPluginManager().registerEvents(listener, this);
    }

    @Override
    public void onDisable() {
        if (game != null) game.shutdown();
        if (display != null) display.stop();
    }
}
