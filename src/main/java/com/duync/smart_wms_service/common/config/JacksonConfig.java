package com.duync.smart_wms_service.common.config;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.duync.smart_wms_service.common.constant.CommonConst;
import com.duync.smart_wms_service.common.util.StringUtil;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.std.StdDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.module.SimpleModule;

// Cấu hình Jackson chuẩn hóa String đầu vào (trim + NFC + "" -> null) và format thống nhất ngày giờ
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(CommonConst.DATE_TIME_FORMAT);

    // Spring Boot tự nạp mọi bean JacksonModule vào ObjectMapper
    @Bean
    JacksonModule appJacksonModule() {
        SimpleModule module = new SimpleModule("app-jackson");

        // String: chuẩn hóa NFC + bỏ ký tự trắng/ẩn 2 đầu; chuỗi rỗng -> null
        module.addDeserializer(String.class, CleanStringDeserializer.CLEAN);

        // LocalDateTime <-> "yyyy-MM-dd HH:mm:ss"
        module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(DATE_TIME));
        module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(DATE_TIME));

        // LocalDate <-> "yyyy-MM-dd"
        module.addSerializer(LocalDate.class, new LocalDateSerializer(DATE));
        module.addDeserializer(LocalDate.class, new LocalDateDeserializer(DATE));

        return module;
    }

    static final class CleanStringDeserializer extends StdDeserializer<String> {

        static final CleanStringDeserializer CLEAN = new CleanStringDeserializer(true);
        static final CleanStringDeserializer RAW = new CleanStringDeserializer(false);

        private final boolean clean;

        private CleanStringDeserializer(boolean clean) {
            super(String.class);
            this.clean = clean;
        }

        // Các trường chứa "password" giữ nguyên ký tự gốc, không chuẩn hóa hay cắt khoảng trắng
        @Override
        public ValueDeserializer<?> createContextual(DeserializationContext ctxt, BeanProperty property) {
            boolean password = property != null
                    && property.getName() != null
                    && property.getName().toLowerCase(Locale.ROOT).contains("password");
            return password ? RAW : CLEAN;
        }

        @Override
        public String deserialize(JsonParser p, DeserializationContext ctxt) {
            if (p.hasToken(JsonToken.START_OBJECT) || p.hasToken(JsonToken.START_ARRAY)) {
                return (String) ctxt.handleUnexpectedToken(String.class, p);
            }
            String value = p.getValueAsString();
            if (value == null) {
                return null;
            }
            if (clean) {
                value = StringUtil.stripInvisible(Normalizer.normalize(value, Normalizer.Form.NFC));
            }
            return value.isEmpty() ? null : value;
        }
    }
}
