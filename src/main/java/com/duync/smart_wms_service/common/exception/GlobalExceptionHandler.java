package com.duync.smart_wms_service.common.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import com.duync.smart_wms_service.common.constant.CommonMessage;
import com.duync.smart_wms_service.common.response.ApiResponse;
import com.duync.smart_wms_service.common.response.ApiResponseFactory;

// Bắt mọi exception -> trả ApiResponse
@RestControllerAdvice
@RequiredArgsConstructor
@Slf4j
public class GlobalExceptionHandler {

    private final ApiResponseFactory responseFactory;

    // lỗi nghiệp vụ (BusinessException, ResourceNotFoundException...)
    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ApiResponse<?>> handleBusiness(BaseException e) {
        log.warn("handleBusiness: type={}, status={} ({}), request={}, msg={}, fields={}, at={}",
                e.getClass().getSimpleName(),
                e.getStatus().value(),
                e.getStatus().name(),
                requestLine(),
                e.getMessage(),
                e.getFieldErrors().keySet(),
                throwSite(e));

        // Chỉ lỗi gắn theo từng ô mới trả map ở data; lỗi thường giữ data rỗng
        ApiResponse<?> body = e.getFieldErrors().isEmpty()
                ? responseFactory.error(e.getStatus(), e.getMessage())
                : responseFactory.error(e.getStatus(), e.getFieldErrors(), e.getMessage());

        return ResponseEntity
                .status(e.getStatus())
                .body(body);
    }

    // 403 - không đủ quyền
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<?>> handleAccessDenied(AccessDeniedException e) {
        log.warn("handleAccessDenied: {}", e.getMessage());
        ApiResponse<?> body = responseFactory.error(HttpStatus.FORBIDDEN, CommonMessage.FORBIDDEN);

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(body);
    }

    // 401 - chưa xác thực
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<?>> handleAuth(AuthenticationException e) {
        log.warn("handleAuth: {}", e.getMessage());
        ApiResponse<?> body = responseFactory.error(HttpStatus.UNAUTHORIZED, CommonMessage.UNAUTHORIZED);

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(body);
    }

    // 400 - validate @Valid body/@ModelAttribute (MethodArgumentNotValidException
    // là con của BindException).
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiResponse<?>> handleValidation(BindException e) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        e.getBindingResult().getFieldErrors()
                .forEach(fe -> fieldErrors.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        log.warn("handleValidation: request={}, fields={}", requestLine(), fieldErrors);

        String message = fieldErrors.isEmpty()
                ? CommonMessage.VALIDATION_ERROR
                : CommonMessage.VALIDATION_ERROR + ": " + String.join(", ", fieldErrors.keySet());

        ApiResponse<?> body = responseFactory.error(HttpStatus.BAD_REQUEST, fieldErrors, message);
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(body);
    }

    // 400 - gộp các lỗi request gửi sai định dạng/thiếu tham số/file quá dung lượng
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MethodArgumentTypeMismatchException.class,
            MaxUploadSizeExceededException.class,
            MultipartException.class,
            ConstraintViolationException.class,
            HandlerMethodValidationException.class
    })
    public ResponseEntity<ApiResponse<?>> handleBadRequest(Exception e) {
        log.warn("handleBadRequest: type={}, request={}, msg={}",
                e.getClass().getSimpleName(), requestLine(), e.getMessage());

        String message = (e instanceof MaxUploadSizeExceededException)
                ? CommonMessage.UPLOAD_SIZE_EXCEEDED
                : CommonMessage.BAD_REQUEST;

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(responseFactory.error(HttpStatus.BAD_REQUEST, message));
    }

    // 409 - xung đột @Version khi nhiều người thao tác đồng thời (tồn kho, đơn hàng)
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<?>> handleOptimisticLock(ObjectOptimisticLockingFailureException e) {
        log.warn("handleOptimisticLock: request={}, msg={}", requestLine(), e.getMessage());
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(responseFactory.error(HttpStatus.CONFLICT, CommonMessage.CONCURRENT_MODIFICATION));
    }

    // 409 - vi phạm ràng buộc DB (trùng UNIQUE, vướng FOREIGN KEY)
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<?>> handleDataIntegrity(DataIntegrityViolationException e) {
        log.warn("handleDataIntegrity: request={}, cause={}",
                requestLine(), e.getMostSpecificCause().getMessage());
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(responseFactory.error(HttpStatus.CONFLICT, CommonMessage.DATA_INTEGRITY_VIOLATION));
    }

    // Fallback cuối: giữ đúng status 404/405/415 của Spring MVC (ErrorResponse), còn lại trả 500
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<?>> handleAll(Exception e) {
        if (e instanceof ErrorResponse er && er.getStatusCode().is4xxClientError()) {
            log.warn("handleClientError: request={}, status={}, msg={}",
                    requestLine(), er.getStatusCode().value(), e.getMessage());
            HttpStatus status = HttpStatus.resolve(er.getStatusCode().value());
            HttpStatus resolved = status != null ? status : HttpStatus.BAD_REQUEST;
            String message = switch (resolved) {
                case NOT_FOUND -> CommonMessage.PATH_NOT_FOUND;
                case METHOD_NOT_ALLOWED -> CommonMessage.METHOD_NOT_ALLOWED;
                case UNSUPPORTED_MEDIA_TYPE -> CommonMessage.UNSUPPORTED_MEDIA_TYPE;
                default -> CommonMessage.BAD_REQUEST;
            };
            return ResponseEntity
                    .status(er.getStatusCode())
                    .headers(er.getHeaders())
                    .body(responseFactory.error(resolved, message));
        }

        // Lỗi hệ thống không lường trước -> log full stacktrace, không lộ chi tiết ra FE
        log.error("Unhandled exception: request={}", requestLine(), e);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(responseFactory.error(HttpStatus.INTERNAL_SERVER_ERROR, CommonMessage.INTERNAL_ERROR));
    }

    // Lấy request line (method + uri) để log
    private String requestLine() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            return request.getMethod() + " " + request.getRequestURI();
        }
        return "-";
    }

    // Dòng code đã ném lỗi, để biết chỗ nào trong ném lỗi
    private String throwSite(Throwable e) {
        StackTraceElement[] stack = e.getStackTrace();
        return stack.length == 0 ? "-" : stack[0].toString();
    }

}
