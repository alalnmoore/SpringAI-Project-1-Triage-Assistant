package com.medical.assistant.tool.chat;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.xkzhangsan.time.nlp.TimeNLP;
import com.xkzhangsan.time.nlp.TimeNLPUtil;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class NaturalTimeParseTool {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter BASE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");

    private final Clock clock;

    public NaturalTimeParseTool() {
        this(Clock.system(DEFAULT_ZONE));
    }

    NaturalTimeParseTool(Clock clock) {
        this.clock = clock == null ? Clock.system(DEFAULT_ZONE) : clock;
    }

    @Tool(
            name = "natural_time_parse_tool",
            description = "Parse a Chinese natural or relative time expression into one normalized date using today's date as the base. Use when exact dates matter for expressions like yesterday, today, the day before yesterday, tomorrow morning, or May 1.")
    public NaturalTimeParseResult naturalTimeParseTool(
            @ToolParam(description = "Original user text or time expression containing natural/relative time.", required = true)
            String text) {
        // 解析中文日期时间字符串
        String date = parseDate(text);
        return new NaturalTimeParseResult(date);
    }

    public record NaturalTimeParseResult(
            @JsonPropertyDescription("Parsed single date in yyyy-MM-dd format. Empty when no natural time expression is found.")
            String date) {
    }

    private String parseDate(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        try {
            // 以指定格式的当前时间作为时间基准
            String timebase = LocalDateTime.now(clock).format(BASE_FORMATTER);
            // 基于基准时间解析时间字符串得到解析结果，如果解析结果是一个时间点List的size为1，如果是一个范围list的size为2
            // TODO TimeNLPUtil.parse(text, timebase);
            List<TimeNLP> values = null;
            if (values == null || values.isEmpty()) {
                return "";
            }
            LocalDateTime localDateTime = values.get(0).getLocalDateTime();
            return localDateTime == null ? "" : localDateTime.toLocalDate().toString();
        } catch (RuntimeException ex) {
            return "";
        }
    }
}
