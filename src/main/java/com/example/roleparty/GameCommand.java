package com.example.roleparty;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** /game start [목표] | stop | rotate | status | reload  (권한 roleparty.admin) */
public final class GameCommand implements BasicCommand {

    private static final List<String> SUBS = List.of("start", "stop", "rotate", "status", "testparty",
            "setlobby", "lobby", "worldcheck", "reload");

    private final RolePartyPlugin plugin;
    private final GameManager game;
    private final PartyManager parties;

    GameCommand(RolePartyPlugin plugin, GameManager game, PartyManager parties) {
        this.plugin = plugin;
        this.game = game;
        this.parties = parties;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "help";
        switch (sub) {
            case "start" -> {
                Goal forced = null;
                if (args.length >= 2) {
                    try {
                        forced = Goal.valueOf(args[1].toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException ex) {
                        Msg.send(sender, "<red>알 수 없는 목표입니다: <goals>",
                                Msg.p("goals", Arrays.toString(Goal.values())));
                        return;
                    }
                }
                game.start(sender, forced);
            }
            case "stop" -> {
                if (game.state() == GameManager.State.LOBBY) { Msg.send(sender, "<gray>진행 중인 게임이 없습니다."); return; }
                game.stop(sender);
            }
            case "rotate" -> {
                if (!game.isRunning()) { Msg.send(sender, "<gray>진행 중인 게임이 없습니다."); return; }
                game.rotate();
                Msg.send(sender, "<green>역할을 강제로 교대했습니다.");
            }
            case "status" -> {
                Msg.send(sender, "상태: <white><state>", Msg.p("state", game.state().name()));
                if (game.isRunning()) {
                    Msg.send(sender, "목표: <white><goal></white> · 경과 <white><elapsed></white> · 다음 교대 <white><next>",
                            Msg.p("goal", game.goal().displayName()), Msg.p("elapsed", Msg.time(game.elapsedSeconds())),
                            Msg.p("next", Msg.time(game.secondsUntilRotate())));
                }
                Msg.send(sender, "파티 수: <white><n>", Msg.p("n", "" + parties.parties().size()));
                Msg.send(sender, "대기실: <white><lobby></white> · 게임 월드: <white><world>",
                        Msg.p("lobby", game.lobby().getWorld().getName()),
                        Msg.p("world", game.worlds().exists() ? game.worlds().overworld().getName() : "없음"));
            }
            case "testparty" -> {
                if (!(source.getExecutor() instanceof Player player)) {
                    Msg.send(sender, "<red>플레이어만 사용할 수 있습니다.");
                    return;
                }
                if (game.state() != GameManager.State.LOBBY) { Msg.send(sender, "<red>게임 중에는 사용할 수 없습니다."); return; }
                Party party = parties.get(player);
                if (party == null) party = parties.create(player);
                int added = parties.fillWithDummies(party);
                Msg.send(player, "<green>테스트 파티 준비: 더미 <n>명 추가 (<size>/<max>). 이제 <white>/game start [목표]</white>",
                        Msg.p("n", "" + added), Msg.p("size", "" + party.size()), Msg.p("max", "" + parties.maxSize()));
                Msg.send(player, "<gray>내가 맡지 않은 역할은 더미가 맡은 것으로 처리됩니다. <white>/game rotate</white> 로 바로 교대해 볼 수 있습니다.");
            }
            case "setlobby" -> {
                if (!(source.getExecutor() instanceof Player player)) {
                    Msg.send(sender, "<red>플레이어만 사용할 수 있습니다.");
                    return;
                }
                if (game.worlds().isGameWorld(player.getWorld())) {
                    Msg.send(sender, "<red>게임 월드는 대기실로 지정할 수 없습니다.");
                    return;
                }
                game.setLobby(player.getLocation());
                Msg.send(sender, "<green>현재 위치를 대기실로 지정했습니다. <gray>(<world>)",
                        Msg.p("world", player.getWorld().getName()));
            }
            case "lobby" -> {
                if (!(source.getExecutor() instanceof Player player)) {
                    Msg.send(sender, "<red>플레이어만 사용할 수 있습니다.");
                    return;
                }
                player.teleport(game.lobby());
            }
            case "worldcheck" -> {
                // 행사 전 점검용: 야생 월드를 실제로 만들고 바로 지워본다
                if (game.state() != GameManager.State.LOBBY) { Msg.send(sender, "<red>게임 중에는 사용할 수 없습니다."); return; }
                long t = System.currentTimeMillis();
                boolean ok = game.worlds().create();
                if (!ok) { Msg.send(sender, "<red>월드 생성 실패 - 서버 로그를 확인하세요."); return; }
                String name = game.worlds().overworld().getName();
                long created = System.currentTimeMillis() - t;
                game.worlds().destroy(game.lobby(), true);
                Msg.send(sender, "<green>월드 생성·삭제 점검 완료: <white><name></white> 생성 <ms>ms (삭제 결과는 서버 로그)",
                        Msg.p("name", name), Msg.p("ms", "" + created));
            }
            case "reload" -> {
                plugin.reloadConfig();
                Msg.send(sender, "<green>config.yml 을 다시 불러왔습니다.");
            }
            default -> Msg.send(sender, "<yellow>/game start [목표] · stop · rotate · status · testparty · setlobby · lobby · worldcheck · reload");
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            return SUBS.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("start")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Arrays.stream(Goal.values()).map(g -> g.name().toLowerCase(Locale.ROOT))
                    .filter(n -> n.startsWith(prefix)).toList();
        }
        return List.of();
    }

    @Override
    public String permission() {
        return "roleparty.admin";
    }
}
