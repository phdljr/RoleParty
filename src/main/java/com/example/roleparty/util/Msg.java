package com.example.roleparty.util;

import com.example.roleparty.game.Role;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

/** MiniMessage 메시지·타이틀 헬퍼 */
public final class Msg {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<gray>[<gold>역할파티</gold>]</gray> ";

    /** 타이틀 표시 시간 프리셋 */
    public static final Title.Times TICK = Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ZERO);
    public static final Title.Times NORMAL = Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500));
    public static final Title.Times LONG = Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(5), Duration.ofSeconds(1));

    private Msg() {}

    public static Component mm(String text, TagResolver... resolvers) {
        return MM.deserialize(text, resolvers);
    }

    /** 접두어 [역할파티] 를 붙여 보냄 */
    public static void send(Audience to, String text, TagResolver... resolvers) {
        to.sendMessage(mm(PREFIX + text, resolvers));
    }

    /** 접두어를 붙여 전체 공지 */
    public static void broadcast(String text, TagResolver... resolvers) {
        Bukkit.broadcast(mm(PREFIX + text, resolvers));
    }

    public static void title(Audience to, String title, String subtitle, Title.Times times, TagResolver... resolvers) {
        to.showTitle(Title.title(mm(title, resolvers), mm(subtitle, resolvers), times));
    }

    /** 사용자 입력(플레이어 이름 등)을 태그 해석 없이 넣는다 */
    public static TagResolver p(String key, Object value) {
        return Placeholder.unparsed(key, String.valueOf(value));
    }

    /** 미리 만든 MiniMessage 조각을 넣는다 */
    public static TagResolver pm(String key, String miniMessage) {
        return Placeholder.parsed(key, miniMessage);
    }

    public static TagResolver pc(String key, Component component) {
        return Placeholder.component(key, component);
    }

    /** MiniMessage 조각에 색을 입힘: colored(RED, "x") → "<red>x</red>" */
    public static String colored(NamedTextColor color, String inner) {
        String c = NamedTextColor.NAMES.key(color);
        return "<" + c + ">" + inner + "</" + c + ">";
    }

    /** 역할이 없는 파티원 (3명 초과 + '남는 사람은 지원' 방식) */
    public static final String SUPPORT = "<gray>지원</gray>";

    /** 역할 이름들, 역할이 없으면 '지원' */
    public static String roles(Set<Role> roles) {
        if (roles.isEmpty()) return SUPPORT;
        return roles.stream().map(Role::mini).collect(Collectors.joining("<gray>+</gray>"));
    }

    /** 역할로 할 수 있는 행동 설명 (일반 텍스트) */
    public static String roleDescription(Set<Role> roles) {
        if (roles.isEmpty()) return "조합·상자·줍기·먹기 같은 공용 행동만 가능";
        return String.join(" / ", roles.stream().map(Role::description).toList());
    }

    /** 값 텍스트에 꺾쇠가 섞여도 MiniMessage 태그로 해석되지 않게 */
    public static String escape(String text) {
        return text.replace("<", "\\<");
    }

    public static String time(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
