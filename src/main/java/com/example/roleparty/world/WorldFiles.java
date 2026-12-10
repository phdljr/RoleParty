package com.example.roleparty.world;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** 월드 폴더 삭제 (파일 잠금이 풀릴 때까지 재시도) */
final class WorldFiles {

    private static final int ATTEMPTS = 5;

    private WorldFiles() {}

    /**
     * @param allowed 안전장치: 이 조건을 통과한 폴더만 지운다
     */
    static void delete(List<Path> folders, Predicate<Path> allowed, Logger log) {
        for (Path folder : folders) {
            if (!allowed.test(folder)) {
                log.warning("게임 월드 폴더가 아니어서 삭제하지 않음: " + folder);
                continue;
            }
            boolean deleted = false;
            for (int attempt = 1; attempt <= ATTEMPTS && !deleted; attempt++) {
                try {
                    deleteRecursively(folder);
                    deleted = true;
                } catch (IOException ex) {
                    try {
                        Thread.sleep(1000L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            log.info((deleted ? "게임 월드 삭제 완료: " : "게임 월드 삭제 실패 (다음 시작 때 재시도): ") + folder);
        }
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }
}
