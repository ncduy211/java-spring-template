package com.duync.template.common.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.duync.template.common.constant.enums.IdempotencyStatus;
import com.duync.template.common.entity.IdempotencyKey;

import jakarta.persistence.LockModeType;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, Long> {

    // Pessimistic lock để sinh FOR UPDATE cho query
    // Để tránh case cả 2 request đều trùng key khi cả 2 xuống catch thì cả key dó lại hết hạn
    // -> Cả 2 đều trả true cho DTO
    // -> Chạy nghiệp vụ 2 lần
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<IdempotencyKey> findByActorAndHttpMethodAndRequestPathAndIdempotencyKey(
            String actor, String httpMethod, String requestPath, String idempotencyKey);

    // Job chạy nền xóa những bản ghi hết hạn
    @Modifying
    @Query("""
                DELETE FROM IdempotencyKey i
                WHERE i.expiresAt < :now
            """)
    int deleteRecordExpired(@Param("now") LocalDateTime now);

    // Tách riêng Transaction của nghiệp vụ và idempotency
    // Xóa thủ công khi nghiệp vụ lỗi
    // Dùng JDQL + @Modifying để JPA đỡ phải chạy 2 câu SQL (SELECT và DELETE)
    @Modifying
    @Query("""
                DELETE FROM IdempotencyKey i
                WHERE i.id = :id AND
                      i.status = :status
            """)
    void deleteByIdAndStatus(@Param("id") Long id, @Param("status") IdempotencyStatus status);
}
