package com.duync.template.common.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

// Các câu thông báo dùng chung toàn hệ thống (response & exception)
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommonMessage {

    public static final String SUCCESS = "Thành công";

    // Lỗi client (4xx)
    public static final String BAD_REQUEST = "Yêu cầu không hợp lệ";
    public static final String VALIDATION_ERROR = "Dữ liệu không hợp lệ";
    public static final String INVALID_VALUE = "Giá trị không hợp lệ";
    public static final String TYPE_MISMATCH = "Giá trị không đúng kiểu dữ liệu";
    public static final String UNAUTHORIZED = "Chưa xác thực hoặc phiên đăng nhập đã hết hạn";
    public static final String FORBIDDEN = "Bạn không có quyền thực hiện chức năng này";
    public static final String ACCOUNT_LOCKED = "Tài khoản của bạn đã bị khóa";
    public static final String ACCOUNT_DISABLED = "Tài khoản chưa được kích hoạt hoặc ngừng hoạt động";
    public static final String ACCOUNT_BLOCKED = "Tài khoản đã bị khóa hoặc ngừng hoạt động";
    public static final String NOT_FOUND = "Không tìm thấy dữ liệu";
    public static final String PATH_NOT_FOUND = "Không tìm thấy đường dẫn yêu cầu";
    public static final String METHOD_NOT_ALLOWED = "Phương thức HTTP không được hỗ trợ";
    public static final String UNSUPPORTED_MEDIA_TYPE = "Kiểu dữ liệu gửi lên không được hỗ trợ";
    public static final String UPLOAD_SIZE_EXCEEDED = "Tệp tải lên vượt quá dung lượng cho phép";
    public static final String CONFLICT = "Dữ liệu đã tồn tại hoặc đang xung đột";
    public static final String DATA_INTEGRITY_VIOLATION = "Dữ liệu bị trùng lặp hoặc đang được sử dụng";
    public static final String CONCURRENT_MODIFICATION = "Dữ liệu vừa được người khác cập nhật, vui lòng tải lại";
    public static final String IDEMPOTENCY_KEY_REQUIRED = "Thiếu header Idempotency-Key";
    public static final String IDEMPOTENCY_KEY_TOO_LONG = "Header Idempotency-Key vượt quá 100 ký tự";
    public static final String IDEMPOTENCY_IN_PROGRESS = "Yêu cầu đang được xử lý, vui lòng không thao tác lặp lại";
    public static final String IDEMPOTENCY_PAYLOAD_MISMATCH = "Idempotency-Key đã được sử dụng cho dữ liệu khác";

    // Lỗi hệ thống (5xx)
    public static final String INTERNAL_ERROR = "Lỗi hệ thống, vui lòng thử lại sau";
    public static final String SHA256_ALGORITHM_NOT_FOUND = "Không tìm thấy thuật toán SHA-256";
}
