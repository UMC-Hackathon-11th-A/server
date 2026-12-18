package com.umc.dopamine.service;

import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 처음 정한 숏폼 순서를 유지해 점수가 바뀌어도 다음 페이지에 같은 재판이 나오지 않게 한다.
 *
 * @author 최준혁
 */
@Component
@RequiredArgsConstructor
public class ShortFeedCursorStore {

    static final int PAGE_SIZE = 10;

    private static final Duration CURSOR_VALIDITY = Duration.ofMinutes(30);
    private static final int MAX_SNAPSHOTS = 256;

    private final Clock clock;
    private final LinkedHashMap<UUID, Snapshot> snapshots = new LinkedHashMap<>();

    synchronized Page firstPage(long memberId, Long categoryId, List<Long> trialIds) {
        if (trialIds.size() <= PAGE_SIZE) {
            return new Page(List.copyOf(trialIds), null);
        }

        Instant now = clock.instant();
        snapshots.values().removeIf(snapshot -> !snapshot.expiresAt().isAfter(now));
        if (snapshots.size() >= MAX_SNAPSHOTS) {
            snapshots.pollFirstEntry();
        }
        UUID snapshotId = UUID.randomUUID();
        Snapshot snapshot = new Snapshot(memberId, categoryId, List.copyOf(trialIds), now.plus(CURSOR_VALIDITY));
        snapshots.put(snapshotId, snapshot);
        return pageOf(snapshotId, snapshot, 0);
    }

    synchronized Page nextPage(long memberId, Long categoryId, String token) {
        Cursor cursor = Cursor.parse(token);
        Snapshot snapshot = snapshots.get(cursor.snapshotId());
        if (snapshot == null || !snapshot.expiresAt().isAfter(clock.instant())
                || snapshot.memberId() != memberId
                || (categoryId != null && !categoryId.equals(snapshot.categoryId()))
                || cursor.offset() >= snapshot.trialIds().size()) {
            throw new BusinessException(ErrorCode.INVALID_CURSOR);
        }
        return pageOf(cursor.snapshotId(), snapshot, cursor.offset());
    }

    private Page pageOf(UUID snapshotId, Snapshot snapshot, int offset) {
        List<Long> trialIds = snapshot.trialIds();
        int end = offset + Math.min(PAGE_SIZE, trialIds.size() - offset);
        String nextCursor = end < trialIds.size() ? snapshotId + "." + end : null;
        return new Page(trialIds.subList(offset, end), nextCursor);
    }

    record Page(List<Long> trialIds, String nextCursor) {
    }

    private record Snapshot(long memberId, Long categoryId, List<Long> trialIds, Instant expiresAt) {
    }

    private record Cursor(UUID snapshotId, int offset) {

        private static Cursor parse(String token) {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 2 || parts[0].length() != 36) {
                throw new BusinessException(ErrorCode.INVALID_CURSOR);
            }
            try {
                UUID snapshotId = UUID.fromString(parts[0]);
                int offset = Integer.parseInt(parts[1]);
                if (offset <= 0 || offset % PAGE_SIZE != 0) {
                    throw new BusinessException(ErrorCode.INVALID_CURSOR);
                }
                return new Cursor(snapshotId, offset);
            } catch (IllegalArgumentException exception) {
                throw new BusinessException(ErrorCode.INVALID_CURSOR);
            }
        }
    }
}
