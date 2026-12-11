package com.duync.template.common.aop.log_execution;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;

import com.duync.template.common.constant.CommonConst;
import com.duync.template.common.util.SecurityUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

// AOP tự động log [REQUEST] / [RESPONSE] / [RESPONSE-ERROR] + thời gian thực thi cho mọi Controller
// và những method/class có gắn @LogExecution.
// @Order(1): chạy VÒNG NGOÀI IdempotencyAspect (@Order(2)), để kể cả khi bị replay hay chặn 409/422 vẫn có log đầy đủ.
@Order(1)
@Aspect
@Component
@RequiredArgsConstructor
public class LogExecutionAspect {

    private final ObjectMapper objectMapper;

    // Giới hạn ký tự của body log (tránh log khổng lồ); cấu hình qua yaml: app.log.max-payload-length
    @Value("${app.log.max-payload-length:1000}")
    private int maxPayloadLength;

    // Chặn các method/class gắn @LogExecution HOẶC mọi class nằm trong package ..controller.. của bất kỳ module nào
    @Around("@annotation(com.duync.template.common.aop.log_execution.LogExecution) "
            + "|| @within(com.duync.template.common.aop.log_execution.LogExecution) "
            + "|| within(com.duync.template..controller..*)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();

        // Tạo logger đứng tên class bị chặn (log. bình thường là gộp chung bước này và bước log nhưng không đổi được class đứng tên)
        Logger logger = LoggerFactory.getLogger(method.getDeclaringClass());

        String http;
        String actor = SecurityUtil.getActor();
        Optional<HttpServletRequest> request = SecurityUtil.getHttpRequest();
        if (request.isPresent()
                && request.get().getMethod() != null
                && !request.get().getMethod().isBlank()) {
            http = request.get().getMethod() + " " + request.get().getRequestURI();
        } else {
            http = method.getName();
        }

        logger.info("[REQUEST] {} - actor={} - body={}", http, actor,
                truncate(argsToJson(signature.getParameterNames(), joinPoint.getArgs())));

        try {
            Object result = joinPoint.proceed();

            if (shouldLogResponse(method)) {
                logger.info("[RESPONSE] {} - {}ms - body={}",
                        http, System.currentTimeMillis() - start, truncate(toJson(result)));

                return result;
            }

            logger.info("[RESPONSE] {} - {}ms", http, System.currentTimeMillis() - start);
            return result;
        } catch (Throwable e) {
            logger.warn("[RESPONSE-ERROR] {} - {}ms - {}", http, System.currentTimeMillis() - start, e.toString());
            throw e;
        }
    }

    // Chuyển list param-arg thành 1 chuỗi json để log
    private String argsToJson(String[] params, Object[] args) {
        if (args == null || args.length == 0) {
            return "[]";
        }

        List<String> json = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (isIgnoreArg(args[i])) {
                continue;
            }
            String paramName = (params != null && i < params.length) ? params[i] : null;
            String prefix = (paramName != null) ? paramName + ": " : "";

            // Che arg nếu tên tham số là các trường nhạy cảm
            if (isSensitive(paramName)) {
                json.add(prefix + "\"" + CommonConst.LOG_SENSITIVE_MASK + "\"");
                continue;
            }

            json.add(prefix + toJson(args[i]));
        }

        return "[" + String.join(", ", json) + "]";
    }

    // Đổi an toàn từng arg sang string
    // Nếu là file thì chỉ lấy tên file và size
    // Nếu không cấu hình ObjectMapper gọi vào getBytes() thì sẽ cực nặng hoặc getInputStream() thì lỗi
    private String toJson(Object arg) {
        if (arg == null || isIgnoreArg(arg)) {
            return "null";
        }

        String binaryDesc = describeBinary(arg);
        if (binaryDesc != null) {
            return binaryDesc;
        }

        // Các trường hợp arg là 1 list file
        // Kiểu Object[]: MultipartFile[] file -> Collection để dùng nhánh Collection
        // List.of() sẽ ném lỗi khi trong items có phần tử null nên dùng Arrays.asList() cho an toàn
        if (arg instanceof Object[] items) {
            return toJson(Arrays.asList(items));
        }
        // Kiểu collection: List<MultipartFile> listFile
        // -> Trả về list tên + size
        if (arg instanceof Collection<?> items) {
            return items.stream()
                    .map(item -> toJson(item))
                    .collect(Collectors.joining(", ", "[", "]"));
        }

        // Các object bình thường
        try {
            JsonNode tree = objectMapper.valueToTree(arg);
            maskSensitive(tree);
            return objectMapper.writeValueAsString(tree);
        } catch (Exception e) {
            return "[" + arg.getClass().getSimpleName() + "]";
        }
    }

    // Convert an toàn dãy nhị phân của MultiparFile trong request hay resource trong response
    private String describeBinary(Object o) {
        if (o instanceof ResponseEntity<?> response && response.getBody() instanceof Resource resource) {
            return "\"ResponseEntity[status=" + response.getStatusCode() + ", resource=" + resource.getFilename()
                    + "]\"";
        }
        if (o instanceof ResponseEntity<?> response && response.getBody() instanceof byte[] bytes) {
            return "\"ResponseEntity[status=" + response.getStatusCode() + ", bytes=" + bytes.length + "]\"";
        }
        if (o instanceof Resource resource) {
            return "\"[Resource: " + resource.getFilename() + "]\"";
        }
        if (o instanceof MultipartFile file) {
            return "\"[MultipartFile: " + file.getOriginalFilename() + ", size=" + file.getSize() + "]\"";
        }
        if (o instanceof InputStream || o instanceof OutputStream) {
            return "\"[Stream]\"";
        }
        if (o instanceof byte[] bytes) {
            return "\"[bytes: " + bytes.length + "]\"";
        }
        return null;
    }

    // Duyệt đệ quy object và mảng, thay giá trị của thuộc tính có tên nhạy cảm bằng ***.
    private void maskSensitive(JsonNode node) {
        if (node instanceof ObjectNode objectNode) {
            for (String name : new ArrayList<>(objectNode.propertyNames())) {
                if (isSensitive(name)) {
                    objectNode.put(name, CommonConst.LOG_SENSITIVE_MASK);
                } else {
                    maskSensitive(objectNode.get(name));
                }
            }
        } else if (node != null && node.isArray()) {
            for (JsonNode child : node) {
                maskSensitive(child);
            }
        }
    }

    // Tham số có tên chứa từ khoá nhạy cảm (mật khẩu, token...) thì không ghi giá trị ra log.
    private boolean isSensitive(String name) {
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return CommonConst.LOG_SENSITIVE_KEYS.stream().anyMatch(lower::contains);
    }

    // Cắt bớt body của log, tránh đoạn log dài khổng lồ
    private String truncate(String input) {
        if (input == null || input.length() <= maxPayloadLength) {
            return input;
        }

        return input.substring(0, maxPayloadLength) + " ... (" + input.length() + " ký tự đã cắt)";
    }

    // Kiểm tra có log response body không (ưu tiên @LogExecution trên method, rồi tới class; mặc định true cho Controller)
    private boolean shouldLogResponse(Method method) {
        LogExecution methodAnnotation = method.getAnnotation(LogExecution.class);
        if (methodAnnotation != null) {
            return methodAnnotation.logResponse();
        }
        LogExecution classAnnotation = method.getDeclaringClass().getAnnotation(LogExecution.class);
        return classAnnotation == null || classAnnotation.logResponse();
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
}
