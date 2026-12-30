package com.duync.template.common.util;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.HexFormat;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import com.duync.template.common.constant.CommonConst;
import com.duync.template.common.constant.CommonMessage;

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

    // Hash chuỗi String bất kỳ(thường dùng cho JSON) thành chuỗi mã 64 ký tự
    public String tosha256(String input) {
        if (input == null) {
            return null;
        }

        try {
            // Đổi String thành byte vì hàm băm của java chỉ nhận byte
            byte[] byteInput = input.getBytes(StandardCharsets.UTF_8);
            // Băm thành mảng 32 byte thô
            MessageDigest digest = MessageDigest.getInstance(CommonConst.HASH_ALGORITHM_SHA256);
            byte[] hashInput = digest.digest(byteInput);

            // Đổi mảng 32 byte thành chuỗi 64 ký tự
            return HexFormat.of().formatHex(hashInput);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(CommonMessage.SHA256_ALGORITHM_NOT_FOUND, e);
        }
    }

    // Gộp các khoảng trắng ở giữa chuỗi
    public String collapseSpaces(String s) {
        if (s == null) {
            return null;
        }
        String cleaned = stripInvisible(s).replaceAll("\\s+", " ");
        return cleaned.isEmpty() ? null : cleaned;
    }

    // Viết hoa chữ đầu tiên của chuỗi String
    public String toUpperCaseFirstString(String s) {
        s = collapseSpaces(s);
        if (s == null || s.isEmpty()) {
            return null;
        }
        return s.substring(0, 1).toUpperCase(CommonConst.VI_LOCALE) + s.substring(1);
    }

    // Viết hoa mỗi chữ cái đầu tiên sau dấu cách
    public String toUpperCaseFirstChars(String s) {
        s = collapseSpaces(s);
        if (s == null || s.isEmpty()) {
            return null;
        }
        s = s.toLowerCase(CommonConst.VI_LOCALE);

        String[] parts = s.split(" ");
        StringBuilder newString = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty()) {
                if (!newString.isEmpty()) {
                    newString.append(' ');
                }
                newString.append(toUpperCaseFirstString(part));
            }
        }

        return newString.toString();
    }

    // Kiểm tra các ký tự không nhìn thấy được
    private boolean isInvisible(int cp) {
        return cp <= ' '
                || Character.isWhitespace(cp)
                || Character.isSpaceChar(cp)
                || Character.getType(cp) == Character.FORMAT;
    }
}
