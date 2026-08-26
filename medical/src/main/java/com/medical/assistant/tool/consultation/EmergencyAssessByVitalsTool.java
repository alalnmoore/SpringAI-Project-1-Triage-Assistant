package com.medical.assistant.tool.consultation;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class EmergencyAssessByVitalsTool {

    // 完整血压形如 120/80 时，急诊客观分级只使用收缩压，也就是斜杠前的数值。
    private static final Pattern SYSTOLIC_FROM_FULL_BLOOD_PRESSURE_PATTERN =
            Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*/\\s*\\d+(?:\\.\\d+)?");
    // 支持单值和区间表达，例如 98、90~94、90-94、90到94、90至94。
    private static final Pattern RANGE_PATTERN =
            Pattern.compile("\\d+(?:\\.\\d+)?(?:\\s*(?:~|-|到|至)\\s*\\d+(?:\\.\\d+)?)?");

    // 匹配整数值如12, 255等，以及小数值1.23等
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+(?:\\.\\d+)?");

    @Tool(
            name = "emergency_assess_by_vitals_tool",
            description = "根据用户已提供的腋温/体温、心率、收缩压、SpO2等生命体征客观数据判断急症分级。"
    )
    public VitalsEmergencyAssessResult emergencyAssessByVitals(
            @ToolParam(description = "腋温或体温原始表达，例如36.5、36.5℃、41.2度。未提供则留空。", required = false)
            String axillaryTemperature,
            @ToolParam(description = "只传收缩压/高压值，例如120或120 mmHg。若用户说120/80，只传120。不要传舒张压或完整血压。未提供则留空。", required = false)
            String systolicBloodPressure,
            @ToolParam(description = "心率原始表达，例如82、82 bpm、185次/分。未提供则留空。", required = false)
            String heartRate,
            @ToolParam(description = "SpO2或血氧饱和度原始表达，例如98、98%、92%。未提供则留空。", required = false)
            String spo2) {

        List<String> matchedCriteria = new ArrayList<>();
        // 分别解析用户输入的腋温，血压，心率，血氧数据，并放入一个ParsedVitals对象中
        ParsedVitals parsedVitals = new ParsedVitals(
                // 解析腋温
                parseSingleNumber(axillaryTemperature),
                // 解析血压
                parseSystolicBloodPressure(systolicBloodPressure),
                // 解析心率
                parseSingleNumber(heartRate),
                // 解析血氧
                parseSingleNumber(spo2));

        int level = 5;
        String levelName = "非急症";

        // 客观分级按最高风险优先匹配：一旦命中 1 级，就不再降级检查 2/3 级。
        if (matchesLevel1(parsedVitals, matchedCriteria)) {
            level = 1;
            levelName = "急危";
        } else if (matchesLevel2(parsedVitals, matchedCriteria)) {
            level = 2;
            levelName = "急重";
        } else if (matchesLevel3(parsedVitals, matchedCriteria)) {
            level = 3;
            levelName = "急症";
        }

        boolean emergency = level <= 4;
        String reason = matchedCriteria.isEmpty()
                ? "未命中1-3级生命体征客观急症指标"
                : "命中" + level + "级客观指标：" + String.join("；", matchedCriteria);
        // 拼接解析出的血压，血氧，心率，腋温值
        String objectiveDataSummary = buildObjectiveDataSummary(parsedVitals);
        return new VitalsEmergencyAssessResult(
                emergency,
                level,
                levelName,
                objectiveDataSummary,
                reason);
    }

    private String buildObjectiveDataSummary(ParsedVitals parsedVitals) {
        List<String> values = new ArrayList<>();
        // 这里保留解析后的客观数值，方便 EmergencyAssessNode 把模型使用到的客观数据写入最终解释。
        addObjectiveData(values, "心率", parsedVitals.heartRate());
        addObjectiveData(values, "收缩压", parsedVitals.systolicBloodPressure());
        addObjectiveData(values, "SpO2", parsedVitals.spo2());
        addObjectiveData(values, "腋温", parsedVitals.axillaryTemperature());
        return values.isEmpty() ? "未提供心率、收缩压、SpO2、腋温" : String.join("；", values);
    }

    private void addObjectiveData(List<String> values, String label, NumericRange value) {
        String text = formatRange(value);
        if (text != null) {
            values.add(label + "=" + text);
        }
    }

    private void addObjectiveData(List<String> values, String label, Double value) {
        if (value != null) {
            values.add(label + "=" + formatNumber(value));
        }
    }

    private String formatRange(NumericRange value) {
        if (value == null) {
            return null;
        }
        if (Double.compare(value.min(), value.max()) == 0) {
            return formatNumber(value.min());
        }
        return formatNumber(value.min()) + "~" + formatNumber(value.max());
    }

    private String formatNumber(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    private boolean matchesLevel1(ParsedVitals vitals, List<String> matchedCriteria) {
        // 1级为立即威胁生命的客观指标，任何一项命中都足以返回急危。
        boolean matched = false;
        // 判断1级指标中的心率范围
        if (below(vitals.heartRate(), 40) || above(vitals.heartRate(), 180)) {
            matchedCriteria.add("心率 > 180次/min 或 < 40次/min");
            matched = true;
        }
        // 判断1级指标中的血压中的收缩压
        if (anyBelow(vitals.systolicBloodPressure(), 70)) {
            matchedCriteria.add("收缩压 < 70 mmHg");
            matched = true;
        }
        // 判断1级指标中的血氧
        if (below(vitals.spo2(), 80)) {
            matchedCriteria.add("SpO2 < 80%");
            matched = true;
        }
        // 判断1级指标中的腋温
        if (above(vitals.axillaryTemperature(), 41)) {
            matchedCriteria.add("腋温 > 41℃");
            matched = true;
        }
        return matched;
    }

    private boolean matchesLevel2(ParsedVitals vitals, List<String> matchedCriteria) {
        // 2级覆盖明显异常但未达到 1 级阈值的生命体征。
        boolean matched = false;
        // 判断2级指标中的心率范围
        if (betweenInclusive(vitals.heartRate(), 150, 180)
                || betweenInclusive(vitals.heartRate(), 40, 50)) {
            matchedCriteria.add("心率 150~180次/min 或 40~50次/min");
            matched = true;
        }
        // 判断2级指标中的收缩压
        if (anyAbove(vitals.systolicBloodPressure(), 200)
                || anyBetweenInclusive(vitals.systolicBloodPressure(), 70, 80)) {
            matchedCriteria.add("收缩压 > 200 mmHg 或 70~80 mmHg");
            matched = true;
        }
        // 判断2级指标中的血氧
        if (betweenInclusive(vitals.spo2(), 80, 90)) {
            matchedCriteria.add("SpO2 80%~90%");
            matched = true;
        }
        return matched;
    }

    private boolean matchesLevel3(ParsedVitals vitals, List<String> matchedCriteria) {
        // 3级表示存在潜在风险，需要急诊优先处理，但客观指标严重程度低于 1/2 级。
        boolean matched = false;
        // 判断3级指标中的心率
        if (betweenInclusive(vitals.heartRate(), 100, 150)
                || betweenInclusive(vitals.heartRate(), 50, 55)) {
            matchedCriteria.add("心率 100~150次/min 或 50~55次/min");
            matched = true;
        }
        // 判断3级指标中的收缩压
        if (anyBetweenInclusive(vitals.systolicBloodPressure(), 180, 200)
                || anyBetweenInclusive(vitals.systolicBloodPressure(), 80, 90)) {
            matchedCriteria.add("收缩压 180~200 mmHg 或 80~90 mmHg");
            matched = true;
        }
        // 判断3级指标中的血氧
        if (betweenInclusive(vitals.spo2(), 90, 94)) {
            matchedCriteria.add("SpO2 90%~94%");
            matched = true;
        }
        return matched;
    }



    // 返回一个解析出的一个范围区间，如果是一个单值，那么范围区间的最小值=最大值=单值
    private NumericRange parseSystolicBloodPressure(String raw) {
        String text = trimToNull(raw);
        if (text == null) {
            return null;
        }
        String normalized = text.replace('～', '~').replace('－', '-').replace('—', '-');
        // 即使上游误传了完整血压，也在工具内兜底取收缩压，避免舒张压影响客观分级。
        Matcher fullBloodPressure = SYSTOLIC_FROM_FULL_BLOOD_PRESSURE_PATTERN.matcher(normalized);
        if (fullBloodPressure.find()) {
            // 只取完整血压数据的舒张压部分 就是 A/B 的前半部分的值A
            double systolic = Double.parseDouble(fullBloodPressure.group(1));
            return new NumericRange(systolic, systolic);
        }
        return parseRange(normalized);
    }

    // 解析出字符串中包含的单个数值
    private Double parseSingleNumber(String raw) {
        String text = trimToNull(raw);
        if (text == null) {
            return null;
        }
        Matcher numberMatcher = NUMBER_PATTERN.matcher(text);
        Double value = null;
        while (numberMatcher.find()) {
            // 依次找到并解析字符串中的每个数值
            value = Double.parseDouble(numberMatcher.group());
        }
        // 最终返回的是字符串中包含的最后一个数值
        return value;
    }

    // 返回一个解析出的一个范围区间，如果是一个单值，那么范围区间的最小值=最大值=单值
    private NumericRange parseRange(String raw) {
        String text = trimToNull(raw);
        if (text == null) {
            return null;
        }
        // 匹配原始字符串中的单个值，或者形如  111/222 111到222 111至222 111-222 111~222 这样的区间字符串，如果有多个则匹配最后一个
        Matcher rangeMatcher = RANGE_PATTERN.matcher(text);
        String rangeText = null;
        while (rangeMatcher.find()) {
            rangeText = rangeMatcher.group();
        }
        if (rangeText == null) {
            return null;
        }
        List<Double> values = new ArrayList<>();
        // 针对RANGE_PATTERN匹配的单个值，或者区间值，解析其中的每个数值
        Matcher numberMatcher = NUMBER_PATTERN.matcher(rangeText);
        while (numberMatcher.find()) {
            // 将解析出的每个值当成是double类型的值添加到values集合
            values.add(Double.parseDouble(numberMatcher.group()));
        }
        if (values.isEmpty()) {
            return null;
        }
        // 为了防止用户把范围输入反了，这里做一个范围的调整前小后大
        double min = values.get(0);
        double max = values.size() > 1 ? values.get(1) : values.get(0);
        // 用户可能写成 94~90，内部统一成 min/max，后续阈值判断只看区间是否相交。
        if (min > max) {
            double temp = min;
            min = max;
            max = temp;
        }
        return new NumericRange(min, max);
    }

    private boolean below(Double value, double threshold) {
        return value != null && value < threshold;
    }

    private boolean above(Double value, double threshold) {
        return value != null && value > threshold;
    }

    private boolean betweenInclusive(Double value, double min, double max) {
        return value != null && value >= min && value <= max;
    }

    private boolean anyBelow(NumericRange range, double threshold) {
        return range != null && range.min() < threshold;
    }

    private boolean anyAbove(NumericRange range, double threshold) {
        return range != null && range.max() > threshold;
    }

    private boolean anyBetweenInclusive(NumericRange range, double min, double max) {
        // 区间值只要与阈值区间有交集，就认为可能命中该级别。
        return range != null && range.max() >= min && range.min() <= max;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    public record VitalsEmergencyAssessResult(boolean emergency,
                                              int triageLevel,
                                              String levelName,
                                              String objectiveDataSummary,
                                              String reason) {
    }

    public record ParsedVitals(Double axillaryTemperature, // 腋温
                               NumericRange systolicBloodPressure, // 血压
                               Double heartRate, // 心率
                               Double spo2) {  //血氧
    }

    // 解析出的范围的最大值，最小值，以及对应的原始字符串
    public record NumericRange(double min,
                               double max) {
    }
}
