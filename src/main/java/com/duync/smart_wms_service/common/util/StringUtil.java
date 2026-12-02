package com.duync.smart_wms_service.common.util;

import java.text.Normalizer;
import java.time.LocalDateTime;

import com.duync.smart_wms_service.common.constant.CommonConst;

import lombok.experimental.UtilityClass;

@UtilityClass
public class StringUtil {
    // Bỏ dấu của tiếng việt và gộp khoảng trắng
    public String normalizeVi(String s) {
        if (s == null)
            return null;
        String nfd = Normalizer.normalize(s, Normalizer.Form.NFD);

        String noDiacritics = nfd.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");

        noDiacritics = noDiacritics
                .replace('đ', 'd')
                .replace('Đ', 'D');
        return noDiacritics.replaceAll("\\s+", " ").trim();
    }

    // Cắt 2 đầu các ký tự trắng/ẩn: khoảng trắng, NBSP (U+00A0), zero-width
    // (U+200B), BOM (U+FEFF), ký tự điều khiển.
    public String stripInvisible(String s) {
        if (s == null) {
            return null;
        }

        int start = 0;
        int end = s.length();

        while (start < end) {
            int cp = s.codePointAt(start);
            if (!isInvisible(cp))
                break;
            start += Character.charCount(cp);
        }

        while (end > start) {
            int cp = s.codePointBefore(end);
            if (!isInvisible(cp))
                break;
            end -= Character.charCount(cp);
        }

        return s.substring(start, end);
    }

    // So sánh không phân biệt hoa thường và bỏ dấu
    public boolean equalsViIgnoreCaseNoAccent(String a, String b) {
        if (a == null || b == null) {
            return a == b;
        }

        String na = normalizeVi(a).toLowerCase();
        String nb = normalizeVi(b).toLowerCase();

        return na.equals(nb);
    }

    // Format lại tên tệp để tải về
    public String formatFileNameWithTime(String fileName) {
        String now = LocalDateTime.now().format(CommonConst.FILE_TIME_FORMAT);

        if (fileName == null || fileName.isBlank()) {
            return CommonConst.DEFAULT_FILE_NAME + now;
        }

        // Tách tên file và hậu tố
        int dotIndex = fileName.lastIndexOf(".");
        String name = dotIndex > 0 ? normalizeVi(fileName.substring(0, dotIndex))
                : normalizeVi(fileName);
        String ext = dotIndex > 0 ? fileName.substring(dotIndex) : "";

        // Chỉ giữ tên số, chữ, dấu ., dâu - và dấu _
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_")
                .replaceAll("_+", "_");

        return name + "_" + now + ext;
    }

    // Kiểm tra các ký tự không nhìn thấy được
    private boolean isInvisible(int cp) {
        return cp <= ' '
                || Character.isWhitespace(cp)
                || Character.isSpaceChar(cp)
                || Character.getType(cp) == Character.FORMAT;
    }
}
