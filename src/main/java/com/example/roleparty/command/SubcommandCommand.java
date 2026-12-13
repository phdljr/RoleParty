package com.example.roleparty.command;

import com.example.roleparty.util.Msg;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * "/명령어 <하위명령> [인자...]" 형태 명령어의 공통 뼈대.
 * 하위 명령 등록, 도움말, 플레이어 전용 검사, 탭 자동완성을 처리한다.
 */
public abstract class SubcommandCommand implements BasicCommand {

    /** 하위 명령 실행 (args 는 하위 명령 이름을 뺀 나머지) */
    @FunctionalInterface
    protected interface Handler {
        void run(CommandSender sender, String[] args);
    }

    @FunctionalInterface
    protected interface PlayerHandler {
        void run(Player player, String[] args);
    }

    /** 하위 명령의 인자 자동완성 (args 는 하위 명령 이름을 뺀 나머지) */
    @FunctionalInterface
    protected interface Suggester {
        Collection<String> suggest(String[] args);
    }

    private record Sub(String usage, Handler handler, Suggester suggester) {}

    private final String label;
    private final Map<String, Sub> subs = new LinkedHashMap<>();

    protected SubcommandCommand(String label) {
        this.label = label;
    }

    protected final void sub(String name, String usage, Handler handler) {
        sub(name, usage, handler, null);
    }

    protected final void sub(String name, String usage, Handler handler, Suggester suggester) {
        subs.put(name, new Sub(usage, handler, suggester));
    }

    /** 플레이어만 쓸 수 있는 하위 명령 */
    protected final void playerSub(String name, String usage, PlayerHandler handler) {
        playerSub(name, usage, handler, null);
    }

    protected final void playerSub(String name, String usage, PlayerHandler handler, Suggester suggester) {
        sub(name, usage, (sender, args) -> {
            if (sender instanceof Player player) {
                handler.run(player, args);
            } else {
                Msg.send(sender, "<red>플레이어만 사용할 수 있습니다.");
            }
        }, suggester);
    }

    @Override
    public final void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getExecutor() instanceof Player p ? p : source.getSender();
        if (args.length == 0) {
            noArgs(sender);
            return;
        }
        Sub sub = subs.get(args[0].toLowerCase(Locale.ROOT));
        if (sub == null) {
            help(sender);
            return;
        }
        sub.handler().run(sender, Arrays.copyOfRange(args, 1, args.length));
    }

    /** 하위 명령 없이 입력했을 때 (기본: 도움말) */
    protected void noArgs(CommandSender sender) {
        help(sender);
    }

    protected final void help(CommandSender sender) {
        String usages = subs.entrySet().stream()
                .map(e -> "/" + label + " " + e.getKey() + (e.getValue().usage().isEmpty() ? "" : " " + e.getValue().usage()))
                .collect(Collectors.joining("  ·  "));
        // 사용법의 <인자> 표기가 태그로 해석되지 않도록 그대로(unparsed) 넣는다
        Msg.send(sender, "<yellow><usages>", Msg.p("usages", usages));
    }

    @Override
    public final Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (args.length <= 1) {
            return startingWith(args.length == 0 ? "" : args[0], subs.keySet().stream());
        }
        Sub sub = subs.get(args[0].toLowerCase(Locale.ROOT));
        if (sub == null || sub.suggester() == null) return List.of();
        return sub.suggester().suggest(Arrays.copyOfRange(args, 1, args.length));
    }

    /** 입력 중인 접두어로 시작하는 후보만 (대소문자 무시) */
    protected static List<String> startingWith(String prefix, Stream<String> candidates) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return candidates.filter(c -> c.toLowerCase(Locale.ROOT).startsWith(p)).toList();
    }
}
