package com.duync.template.common.job;

import java.time.LocalDateTime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.duync.template.common.repository.IdempotencyKeyRepository;
import com.duync.template.common.constant.CommonConst;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

// Job chạy mỗi 3h sáng để xóa các key đã quá hạn tồn tại
// Đây là db kỹ thuật nên xóa thẳng luôn để giải phóng bộ nhớ chứ không cần xóa mềm
@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class IdempotencyCleanupJob {

    IdempotencyKeyRepository idempotencyRepository;

    @Scheduled(cron = "${app.idempotency.cleanup-cron:0 0 3 * * *}", zone = CommonConst.TIMEZONE)
    @Transactional
    public void cleanExpiredKeys() {
        LocalDateTime now = LocalDateTime.now();

        int count = idempotencyRepository.deleteRecordExpired(now);

        if (count > 0) {
            log.info("[{}] Đã dọn thành công {} idempotency key hết hạn", now, count);
        }
    }
}
