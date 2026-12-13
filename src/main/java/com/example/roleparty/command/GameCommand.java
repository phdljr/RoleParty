package com.example.roleparty.command;

import com.example.roleparty.config.Settings;
import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.GameState;
import com.example.roleparty.game.Goal;
import com.example.roleparty.game.GoalPool;
import com.example.roleparty.lobby.LobbyService;
import com.example.roleparty.lobby.LobbyWorld;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.ui.settings.SettingsGui;
import com.example.roleparty.util.Msg;
import com.example.roleparty.util.Permissions;
import com.example.roleparty.world.GameWorlds;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** /game … 관리자 명령어 (권한 roleparty.admin) */
public final class GameCommand extends SubcommandCommand {

    private final Settings settings;
    private final GameManager game;
    private final PartyManager parties;
    private final LobbyService lobby;
    private final GameWorlds worlds;

    public GameCommand(Settings settings, GameManager game, PartyManager parties, SettingsGui settingsGui) {
        super("game");
        this.settings = settings;
        this.game = game;
        this.parties = parties;
        this.lobby = game.lobby();
        this.worlds = game.worlds();

        sub("start", "[목표]", this::start, args -> args.length == 1
                ? startingWith(args[0], Arrays.stream(Goal.values()).map(g -> g.name().toLowerCase(Locale.ROOT)))
                : List.of());
        sub("stop", "", (sender, args) -> stop(sender));
        playerSub("settings", "", (player, args) -> settingsGui.openSettings(player));
        playerSub("goals", "", (player, args) -> settingsGui.openGoals(player));
        sub("rotate", "", (sender, args) -> rotate(sender));
        sub("status", "", (sender, args) -> status(sender));
        playerSub("testparty", "", (player, args) -> testParty(player));
        playerSub("setlobby", "", (player, args) -> setLobby(player));
        playerSub("lobby", "", (player, args) -> player.teleport(lobby.location()));
        sub("rebuildlobby", "", (sender, args) -> rebuildLobby(sender));
        sub("worldcheck", "", (sender, args) -> worldCheck(sender));
        sub("reload", "", (sender, args) -> {
            settings.reload();
            Msg.send(sender, "<green>config.yml 을 다시 불러왔습니다.");
        });
    }

    @Override
    public String permission() {
        return Permissions.ADMIN;
    }

    /** 대기 중에만 쓸 수 있는 명령 */
    private boolean inLobby(CommandSender sender) {
        if (game.state() == GameState.LOBBY) return true;
        Msg.send(sender, "<red>게임 중에는 사용할 수 없습니다.");
        return false;
    }

    private boolean running(CommandSender sender) {
        if (game.state() != GameState.LOBBY) return true;
        Msg.send(sender, "<gray>진행 중인 게임이 없습니다.");
        return false;
    }

    private void start(CommandSender sender, String[] args) {
        Goal forced = null;
        if (args.length >= 1) {
            forced = GoalPool.byName(args[0]);
            if (forced == null) {
                Msg.send(sender, "<red>알 수 없는 목표입니다. <gray>/game goals 메뉴나 탭 자동완성으로 확인하세요.");
                return;
            }
        }
        game.start(sender, forced);
    }

    private void stop(CommandSender sender) {
        if (running(sender)) game.stop(sender);
    }

    private void rotate(CommandSender sender) {
        if (!game.isRunning()) {
            Msg.send(sender, "<gray>진행 중인 게임이 없습니다.");
            return;
        }
        game.rotate();
        Msg.send(sender, "<green>역할을 강제로 교대했습니다.");
    }

    private void status(CommandSender sender) {
        Msg.send(sender, "상태: <white><state>", Msg.p("state", game.state().name()));
        if (game.isRunning()) {
            Msg.send(sender, "목표: <white><goal></white> · 경과 <white><elapsed></white> · 다음 교대 <white><next>",
                    Msg.p("goal", game.goal().displayName()), Msg.p("elapsed", Msg.time(game.elapsedSeconds())),
                    Msg.p("next", Msg.time(game.secondsUntilRotate())));
        }
        Msg.send(sender, "파티 수: <white><n>", Msg.p("n", parties.parties().size()));
        Msg.send(sender, "대기실: <white><lobby></white> · 게임 월드: <white><world>",
                Msg.p("lobby", lobby.location().getWorld().getName()),
                Msg.p("world", worlds.exists() ? worlds.overworld().getName() : "없음"));
    }

    private void testParty(Player player) {
        if (!inLobby(player)) return;
        Party party = parties.get(player);
        if (party == null) party = parties.create(player);
        int added = parties.fillWithDummies(party);
        Msg.send(player, "<green>테스트 파티 준비: 더미 <n>명 추가 (<size>/<max>). 이제 <white>/game start [목표]</white>",
                Msg.p("n", added), Msg.p("size", party.size()), Msg.p("max", parties.maxSize()));
        Msg.send(player, "<gray>내가 맡지 않은 역할은 더미가 맡은 것으로 처리됩니다. <white>/game rotate</white> 로 바로 교대해 볼 수 있습니다.");
    }

    private void setLobby(Player player) {
        if (worlds.isGameWorld(player.getWorld())) {
            Msg.send(player, "<red>게임 월드는 대기실로 지정할 수 없습니다.");
            return;
        }
        if (!lobby.canBeLobby(player.getLocation())) {
            Msg.send(player, "<red>콜로세움 안에서만 대기실 위치를 지정할 수 있습니다. <white>/game lobby</white> 로 이동하세요.");
            return;
        }
        lobby.setLocation(player.getLocation());
        Msg.send(player, "<green>현재 위치를 대기실로 지정했습니다. <gray>(<world>)", Msg.p("world", player.getWorld().getName()));
    }

    private void rebuildLobby(CommandSender sender) {
        LobbyWorld colosseum = lobby.colosseum();
        if (colosseum == null) {
            Msg.send(sender, "<red>콜로세움 대기실을 쓰지 않는 설정입니다 (lobby.colosseum: false).");
            return;
        }
        long t = System.currentTimeMillis();
        int blocks = colosseum.rebuild();
        for (Player p : colosseum.world().getPlayers()) p.teleport(lobby.location());
        Msg.send(sender, "<green>콜로세움을 다시 지었습니다. (블럭 <n>개, <ms>ms)",
                Msg.p("n", blocks), Msg.p("ms", System.currentTimeMillis() - t));
    }

    /** 행사 전 점검용: 야생 월드를 실제로 만들고 바로 지워본다 */
    private void worldCheck(CommandSender sender) {
        if (!inLobby(sender)) return;
        long t = System.currentTimeMillis();
        if (!worlds.create()) {
            Msg.send(sender, "<red>월드 생성 실패 - 서버 로그를 확인하세요.");
            return;
        }
        String name = worlds.overworld().getName();
        long created = System.currentTimeMillis() - t;
        worlds.destroy(lobby.location(), true);
        Msg.send(sender, "<green>월드 생성·삭제 점검 완료: <white><name></white> 생성 <ms>ms (삭제 결과는 서버 로그)",
                Msg.p("name", name), Msg.p("ms", created));
    }
}
