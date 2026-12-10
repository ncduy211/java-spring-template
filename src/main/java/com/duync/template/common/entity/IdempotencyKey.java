package com.duync.template.common.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import com.duync.template.common.constant.enums.IdempotencyStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

/**
 * Lưu khóa idempotency để chống gửi trùng request ghi (double-click / retry mạng)
 * và phát lại response cũ khi retry hợp lệ. Không kế thừa BaseEntity vì xóa cứng theo TTL.
 */
@Entity
@Table(
        name = "sys_idempotency_keys",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_idempotency_scope",
                columnNames = { "actor", "http_method", "request_path", "idempotency_key" }))
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class IdempotencyKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    Long id;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    String idempotencyKey;

    @Column(name = "actor", nullable = false, length = 100)
    String actor;

    @Column(name = "http_method", nullable = false, length = 10)
    String httpMethod;

    @Column(name = "request_path", nullable = false, length = 255)
    String requestPath;

    @Column(name = "request_hash", nullable = false, length = 64)
    String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    IdempotencyStatus status;

    @Column(name = "http_status")
    Integer httpStatus;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "response_body", columnDefinition = "MEDIUMTEXT")
    String responseBody;

    @Column(name = "locked_until", nullable = false)
    LocalDateTime lockedUntil;

    @Column(name = "expires_at", nullable = false)
    LocalDateTime expiresAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;
}
