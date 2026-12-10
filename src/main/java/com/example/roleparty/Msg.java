package com.example.roleparty;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.Set;
import java.util.stream.Collectors;

/** MiniMessage 메시지 헬퍼 */
public final class Msg {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<gray>[<gold>역할파티</gold>]</gray> ";

    private Msg() {}

    public static Component mm(String text, TagResolver... resolvers) {
        return MM.deserialize(text, resolvers);
    }

    public static void send(Audience to, String text, TagResolver... resolvers) {
        to.sendMessage(mm(PREFIX + text, resolvers));
    }

    /** 사용자 입력(플레이어 이름 등)을 태그 해석 없이 넣는다 */
    public static TagResolver p(String key, String value) {
        return Placeholder.unparsed(key, value);
    }

    /** 미리 만든 MiniMessage 조각을 넣는다 */
    public static TagResolver pm(String key, String miniMessage) {
        return Placeholder.parsed(key, miniMessage);
    }

    public static String roles(Set<Role> roles) {
        if (roles.isEmpty()) return "<gray>없음</gray>";
        return roles.stream().map(Role::mini).collect(Collectors.joining("<gray>+</gray>"));
    }

    public static String time(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
