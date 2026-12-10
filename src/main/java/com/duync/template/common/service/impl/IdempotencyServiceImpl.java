package com.duync.template.common.service.impl;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.duync.template.common.constant.CommonConst;
import com.duync.template.common.constant.CommonMessage;
import com.duync.template.common.constant.enums.IdempotencyStatus;
import com.duync.template.common.entity.IdempotencyKey;
import com.duync.template.common.exception.BusinessException;
import com.duync.template.common.model.dto.IdempotencyAcquireDto;
import com.duync.template.common.repository.IdempotencyKeyRepository;
import com.duync.template.common.service.IdempotencyService;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class IdempotencyServiceImpl implements IdempotencyService {

    IdempotencyKeyRepository idempotencyRepository;
    // Khai báo TransactionTemplate để chỉ gắn transaction cho 1 đoạn code thay vì cả method
    TransactionTemplate requiresNewTx;

    public IdempotencyServiceImpl(
            IdempotencyKeyRepository idempotencyRepository,
            PlatformTransactionManager transactionManager) {
        this.idempotencyRepository = idempotencyRepository;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

    }

    // Ghi key, status và thông tin của request vào db
    @Override
    public IdempotencyAcquireDto tryAcquire(
            String actor,
            String httpMethod,
            String requestPath,
            String idempotencyKey,
            String requestHash,
            int lockSeconds,
            int ttlSeconds) {

        LocalDateTime now = LocalDateTime.now();
        String safeActor = (actor == null || actor.isBlank())
                ? CommonConst.ANONYMOUS_USER
                : actor.substring(0, Math.min(actor.length(), 100));

        try {
            return requiresNewTx.execute(tx -> saveProcessing(new IdempotencyKey(), safeActor, httpMethod, requestPath,
                    idempotencyKey, requestHash, lockSeconds, ttlSeconds, now));

            // Bắt lỗi DataIntegrityViolationException trùng key (tồn tại duy nhất)
        } catch (DataIntegrityViolationException ex) {
            return requiresNewTx.execute(tx -> {
                IdempotencyKey existing = idempotencyRepository
                        .findByActorAndHttpMethodAndRequestPathAndIdempotencyKey(safeActor, httpMethod, requestPath,
                                idempotencyKey)
                        // Bản ghi bị xóa ngay sau khi bắt lỗi trùng key, vẫn trả lỗi
                        // Thử lại lần nữa là được
                        .orElseThrow(
                                () -> new BusinessException(HttpStatus.CONFLICT,
                                        CommonMessage.IDEMPOTENCY_IN_PROGRESS));

                return handleExisting(existing, safeActor, httpMethod, requestPath,
                        idempotencyKey, requestHash, lockSeconds, ttlSeconds, now);
            });
        }
    }

    // Transaction nghiệp vụ commit thành công -> update trạng thái và ghi response
    // Vì transacion nghiệp vũ đã thành công nên dù bước commit này có lỗi cũng chỉ log chứ không throw
    // -> Tránh trả lỗi khi đã ghi db thành công
    @Override
    public void markCompleted(Long recordId, int httpStatus, String responseBody) {
        try {
            requiresNewTx.executeWithoutResult(tx -> {
                Optional<IdempotencyKey> existingOp = idempotencyRepository.findById(recordId);
                if (existingOp.isPresent()) {
                    IdempotencyKey existing = existingOp.get();

                    existing.setHttpStatus(httpStatus);
                    existing.setStatus(IdempotencyStatus.COMPLETED);
                    existing.setResponseBody(responseBody);

                    idempotencyRepository.save(existing);
                } else {
                    log.warn("Không tìm thấy idempotencyKey recordId={} để cập nhật COMPLETED", recordId);
                }
            });
        } catch (Exception e) {
            log.warn("Không thể commit idempotencyKey recordId={} ", recordId, e);
        }
    }

    // Nếu nghiệp vụ bị lỗi -> Xóa luôn key của nghiệp vụ đó
    // -> Khi để người dùng gọi lại sẽ không bị lỗi trùng key
    // catch chỉ log chứ không throw -> Tránh nuốt luôn lỗi của nghiệp vụ
    @Override
    public void deleteErrorRecord(Long recordId) {
        try {
            requiresNewTx.executeWithoutResult(tx -> {
                idempotencyRepository.deleteByIdAndStatus(recordId, IdempotencyStatus.PROCESSING);
            });
        } catch (Exception e) {
            log.warn("Lỗi nghiệp vụ nhưng không thể xóa idempotencyKey recordId={} ", recordId, e);
        }
    }

    // Method mapper sang DTO
    private IdempotencyAcquireDto saveProcessing(
            IdempotencyKey entity,
            String actor,
            String httpMethod,
            String requestPath,
            String idempotencyKey,
            String requestHash,
            int lockSeconds,
            int ttlSeconds,
            LocalDateTime now) {
        entity.setActor(actor);
        entity.setHttpMethod(httpMethod);
        entity.setRequestPath(requestPath);
        entity.setIdempotencyKey(idempotencyKey);
        entity.setRequestHash(requestHash);
        entity.setStatus(IdempotencyStatus.PROCESSING);
        entity.setHttpStatus(null);
        entity.setResponseBody(null);
        entity.setLockedUntil(now.plusSeconds(lockSeconds));
        entity.setExpiresAt(now.plusSeconds(ttlSeconds));

        IdempotencyKey saved = idempotencyRepository.saveAndFlush(entity);
        return IdempotencyAcquireDto.acquired(saved.getId());
    }

    // Xử lý khi tìm thấy key bị trùng
    private IdempotencyAcquireDto handleExisting(
            IdempotencyKey existing,
            String safeActor,
            String httpMethod,
            String requestPath,
            String idempotencyKey,
            String requestHash,
            int lockSeconds,
            int ttlSeconds,
            LocalDateTime now) {

        // Hết hạn tồn tại của key rồi nhưng job chưa kịp dọn
        if (existing.getExpiresAt().isBefore(now)) {
            return saveProcessing(existing, safeActor, httpMethod, requestPath, idempotencyKey, requestHash,
                    lockSeconds, ttlSeconds, now);
        }

        // Lỡ fe tạo trùng key cho 1 API này mà khác payload thì vẫn ném lỗi
        // Nếu fe code chuẩn thì gần như không bao giờ bị trùng key khi khác payload
        // Ném lỗi để tránh dùng tool như postman không đổi key mà spam request
        if (!existing.getRequestHash().equals(requestHash)) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_CONTENT,
                    CommonMessage.IDEMPOTENCY_PAYLOAD_MISMATCH);
        }

        if (existing.getStatus() == IdempotencyStatus.PROCESSING) {
            // Trạng thái đang xử lý mà thời gian lock vẫn còn -> đang có request chạy thật
            if (existing.getLockedUntil().isAfter(now)) {
                throw new BusinessException(HttpStatus.CONFLICT, CommonMessage.IDEMPOTENCY_IN_PROGRESS);
            }

            // Trạng thái đang xử lý mà hết thòi gian lock rồi -> request trước chết giữa chừng
            // -> Không chạy được vào hàm markCompleted hoặc hàm deleteErrorRecord để commit hoặc xóa
            // -> Cho phép qua
            return saveProcessing(existing, safeActor, httpMethod, requestPath, idempotencyKey, requestHash,
                    lockSeconds, ttlSeconds, now);
        }

        // Trạng thái đã hoàn thành thì trả về response với status cũ để fe biết request không bị lỗi
        int httpStatus = existing.getHttpStatus() != null ? existing.getHttpStatus()
                : HttpStatus.OK.value();
        return IdempotencyAcquireDto.replay(httpStatus, existing.getResponseBody());
    }
}
