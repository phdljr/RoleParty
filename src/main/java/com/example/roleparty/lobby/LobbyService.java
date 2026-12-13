package com.example.roleparty.lobby;

import com.example.roleparty.config.Settings;
import com.example.roleparty.util.Permissions;
import com.example.roleparty.util.PlayerStates;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * 대기실: 위치, 범위, 보내기.
 *  - 콜로세움 사용 시: 저장된 위치(콜로세움 안일 때만) 또는 경기장 중앙, 콜로세움 밖으로 이동 불가
 *  - 미사용 시: 저장된 위치 또는 기본 월드 스폰, 범위 제한 없음
 */
public final class LobbyService {

    private final Settings settings;
    /** null 이면 콜로세움 미사용 */
    private final LobbyWorld colosseum;

    public LobbyService(Settings settings, LobbyWorld colosseum) {
        this.settings = settings;
        this.colosseum = colosseum;
    }

    public LobbyWorld colosseum() { return colosseum; }

    public Location location() {
        Location saved = settings.savedLobby();
        if (colosseum != null) {
            return saved != null && canBeLobby(saved) ? saved : colosseum.spawn();
        }
        return saved != null ? saved : Bukkit.getWorlds().getFirst().getSpawnLocation().add(0.5, 0, 0.5);
    }

    public boolean isLobbyWorld(World world) {
        return world != null && world.equals(location().getWorld());
    }

    /** 대기실 이동 가능 범위 안인지 (콜로세움 미사용이거나 다른 월드면 true) */
    public boolean isInsideArea(Location loc) {
        if (colosseum == null || !loc.getWorld().equals(colosseum.world())) return true;
        return colosseum.isInside(loc);
    }

    /** 이 위치를 대기실로 지정할 수 있는지 (콜로세움 사용 시 콜로세움 안만) */
    public boolean canBeLobby(Location loc) {
        return colosseum == null || (loc.getWorld().equals(colosseum.world()) && colosseum.isInside(loc));
    }

    public void setLocation(Location loc) {
        settings.saveLobby(loc);
    }

    /** 대기실에서 플레이어끼리 공격 가능 여부 */
    public boolean pvpEnabled() {
        return settings.lobbyPvp();
    }

    public GameMode gameMode() {
        return settings.lobbyGameMode();
    }

    /** 관리자가 아니면 대기실 게임모드 적용 */
    public void applyGameMode(Player p) {
        if (!p.hasPermission(Permissions.ADMIN)) p.setGameMode(gameMode());
    }

    /** 플레이어를 대기실로 보내고 상태 초기화 */
    public void send(Player p) {
        PlayerStates.reset(p, gameMode());
        p.setRespawnLocation(null);
        p.teleport(location());
    }
}
