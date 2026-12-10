package com.duync.template.common.model.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

/**
 * Kết quả sau khi xin khóa idempotency:
 * - acquired = true  -> chiếm được khóa mới, dùng recordId để markCompleted/release.
 * - acquired = false -> request lặp đã hoàn tất trước đó, dùng httpStatus + responseBody để trả lại.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class IdempotencyAcquireDto {

    // Trả true/false để AOP biết bước tiếp theo làm gì
    boolean acquired;
    Long recordId;
    int httpStatus;
    String responseBody;

    public static IdempotencyAcquireDto acquired(Long recordId) {
        return IdempotencyAcquireDto.builder()
                .acquired(true)
                .recordId(recordId)
                .build();
    }

    public static IdempotencyAcquireDto replay(int httpStatus, String responseBody) {
        return IdempotencyAcquireDto.builder()
                .acquired(false)
                .httpStatus(httpStatus)
                .responseBody(responseBody)
                .build();
    }
}
