package com.duync.template.common.aop.idempotency;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;

import com.duync.template.common.service.IdempotencyService;
import com.duync.template.common.util.SecurityUtil;
import com.duync.template.common.util.StringUtil;

import com.duync.template.common.constant.CommonConst;
import com.duync.template.common.constant.CommonMessage;
import com.duync.template.common.exception.BusinessException;
import com.duync.template.common.model.dto.IdempotencyAcquireDto;
import com.duync.template.common.response.ApiResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

// Tạo proxy để chặn những method có gắn @Idempotent
// Không gắn @Transaction ở đây vì đã có service tự quản lý thao tác với db
@Slf4j
@Order(2)
@Aspect
@Component
@RequiredArgsConstructor
public class IdempotencyAspect {

    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    @Around("@annotation(idempotent)")
    public Object around(ProceedingJoinPoint joinPoint, Idempotent idempotent) throws Throwable {
        Optional<HttpServletRequest> optional = SecurityUtil.getHttpRequest();
        if (optional.isEmpty()) {
            log.warn("Không lấy được thông tin HTTP Request");
            return joinPoint.proceed();
        }
        HttpServletRequest request = optional.get();

        String idempotencyKey = request.getHeader(CommonConst.HEADER_IDEMPOTENCY_KEY);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            if (idempotent.required()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, CommonMessage.IDEMPOTENCY_KEY_REQUIRED);
            }

            return joinPoint.proceed();
        }
        idempotencyKey = idempotencyKey.trim();
        if (idempotencyKey.length() > CommonConst.IDEMPOTENCY_KEY_MAX_LENGTH) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, CommonMessage.IDEMPOTENCY_KEY_TOO_LONG);
        }

        String actor = SecurityUtil.getActor();
        String method = request.getMethod();
        String requestPath = request.getRequestURI();
        String requestHash = requestHasher(joinPoint);

        IdempotencyAcquireDto dto = idempotencyService.tryAcquire(actor, method, requestPath,
                idempotencyKey, requestHash, idempotent.lockSeconds(), idempotent.ttlSeconds());

        if (dto.isAcquired()) {
            return executeAndRecord(joinPoint, dto);
        }
        return replayResponse(joinPoint, dto);
    }

    // Lấy payload của request và hash thành mã 64 ký tự
    private String requestHasher(ProceedingJoinPoint joinPoint) {
        List<Object> payload = new ArrayList<>();
        // Nạp các tham số truyền vào ở controller vào payload để hash
        for (Object arg : joinPoint.getArgs()) {
            if (isIgnoreArg(arg)) {
                continue;
            }

            payload.add(normalizeArg(arg));
        }

        // Đổi payload -> String(JSON) -> Mã băm
        String json = objectMapper.writeValueAsString(payload);
        return StringUtil.tosha256(json);
    }

    // Cho chạy tiếp nghiệp vụ nếu không trùng key
    // Sau đó update trạng thái hoặc xóa key nếu nghiệp vụ lỗi
    private Object executeAndRecord(ProceedingJoinPoint joinPoint, IdempotencyAcquireDto dto) throws Throwable {
        try {
            Object result = joinPoint.proceed();

            int httpStatus = getHttpStatusOfApiResponse(result);
            String responseBody = (result == null) ? null : objectMapper.writeValueAsString(result);

            idempotencyService.markCompleted(dto.getRecordId(), httpStatus, responseBody);

            return result;
        } catch (Throwable e) {
            // Nếu lỗi ở nghiệp vụ thì gọi hàm xóa luôn key
            idempotencyService.deleteErrorRecord(dto.getRecordId());
            throw e;
        }
    }

    // Trả lại response cũ nếu bị trùng key
    private Object replayResponse(ProceedingJoinPoint joinPoint, IdempotencyAcquireDto dto) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();

        if (signature.getReturnType() == void.class || signature.getReturnType() == Void.class
                || dto.getResponseBody() == null) {
            return null;
        }

        // signature.getReturnType() chỉ lấy được class chứ không lấy được generic bên trong
        // -> Gọi qua getMethod thì lấy được toàn bộ
        // readVallue không đọc được kiểu Type nên dùng mapper đổi sang JavaType mới đọc được
        JavaType returnType = objectMapper.constructType(signature.getMethod().getGenericReturnType());

        // Ném vào chuỗi JSON của responseBody của request bị trùng key trước và khuôn để mapper convert là returnType
        return objectMapper.readValue(dto.getResponseBody(), returnType);
    }

    // Lấy http status từ ApiResponse của nghiệp vụ đã chạy xong
    private int getHttpStatusOfApiResponse(Object result) {
        if (result instanceof ApiResponse<?> api && api.getCode() != null) {
            try {
                return HttpStatus.valueOf(api.getCode()).value();
            } catch (IllegalArgumentException ignored) {
                return HttpStatus.OK.value();
            }
        }
        return HttpStatus.OK.value();
    }

    // Nếu tham số là các biến này thì bỏ qua
    // Tránh ObjectMapper gọi tất cả getter trong đó có getInputStream() sẽ báo lỗi
    // Hoặc tham chiếu vô hạn vì các object của Tomcat/Servlet chỏ đến nhau
    // Request BÌNH THƯỜNG thì KHÔNG BAO GIỜ gửi các object này nên bỏ qua luôn không cấu hình như MultipartFile
    private boolean isIgnoreArg(Object arg) {
        return arg instanceof HttpServletRequest
                || arg instanceof HttpServletResponse
                || arg instanceof BindingResult;
    }

    // Nếu là file thì chỉ lấy tên file và size
    // Nếu không cấu hình ObjectMapper gọi vào getBytes() thì sẽ cực nặng hoặc getInputStream() thì lỗi
    private Object normalizeArg(Object arg) {
        if (arg instanceof MultipartFile file) {
            return file.getOriginalFilename() + ":" + file.getSize();
        }

        // Các trường hợp arg là 1 list file
        // Kiểu Object[]: MultipartFile[] file -> Collection để dùng nhánh Collection
        // List.of() sẽ ném lỗi khi trong items có phần tử null nên dùng Arrays.asList() cho an toàn
        if (arg instanceof Object[] items) {
            return normalizeArg(Arrays.asList(items));
        }
        // Kiểu collection: List<MultipartFile> listFile
        // -> Trả về list tên + size
        if (arg instanceof Collection<?> items) {
            return items.stream()
                    .map(item -> normalizeArg(item))
                    .toList();
        }

        return arg;
    }
}
