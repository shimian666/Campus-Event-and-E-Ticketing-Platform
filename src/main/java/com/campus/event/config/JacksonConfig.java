package com.campus.event.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalTimeSerializer;
import tools.jackson.databind.module.SimpleModule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 全局 JSON 格式约定，落地需求文档 3.7 节。
 *
 * <p>Spring Boot 4 默认使用 Jackson 3（tools.jackson 包），因此这里用的是
 * JsonMapperBuilderCustomizer + ValueSerializer，而不是 Boot 3 时代的 ObjectMapper 定制。
 *
 * <p>两处约定：
 * <ul>
 *   <li>时间出参/入参统一 {@code yyyy-MM-dd HH:mm:ss}，日期 {@code yyyy-MM-dd}，不返回时间戳数字；</li>
 *   <li>金额统一字符串两位小数，避免 JS 浮点精度问题。</li>
 * </ul>
 */
@Configuration
public class JacksonConfig {

    public static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    public static final String DATE_PATTERN = "yyyy-MM-dd";
    public static final String TIME_PATTERN = "HH:mm:ss";
    public static final int MONEY_SCALE = 2;

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern(DATE_PATTERN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern(TIME_PATTERN);

    @Bean
    public JsonMapperBuilderCustomizer campusJsonCustomizer() {
        SimpleModule module = new SimpleModule("campus-json");
        module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(DATE_TIME));
        module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(DATE_TIME));
        module.addSerializer(LocalDate.class, new LocalDateSerializer(DATE));
        module.addDeserializer(LocalDate.class, new LocalDateDeserializer(DATE));
        module.addSerializer(LocalTime.class, new LocalTimeSerializer(TIME));
        module.addDeserializer(LocalTime.class, new LocalTimeDeserializer(TIME));
        module.addSerializer(BigDecimal.class, new MoneySerializer());
        return builder -> builder.addModule(module);
    }

    /**
     * BigDecimal 一律按两位小数的字符串输出：68 → "68.00"，128.5 → "128.50"。
     * 项目里 BigDecimal 只用于金额，因此不需要按字段区分。
     */
    private static class MoneySerializer extends ValueSerializer<BigDecimal> {

        @Override
        public void serialize(BigDecimal value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
            gen.writeString(value.setScale(MONEY_SCALE, RoundingMode.HALF_UP).toPlainString());
        }

        @Override
        public Class<?> handledType() {
            return BigDecimal.class;
        }
    }
}
