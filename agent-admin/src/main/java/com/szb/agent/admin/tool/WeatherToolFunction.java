package com.szb.agent.admin.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;

/**
 * 实时天气查询工具，由 Spring AI 自动扫描并提供给 LLM 绑定使用。
 * Bean 名称统一为 "weather_query"。
 */
@Slf4j
@Component
public class WeatherToolFunction implements BaseTool {

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    // WMO (World Meteorological Organization) 天气编码映射表
    private static final Map<Integer, String> WEATHER_CODE_MAP = new HashMap<>();

    static {
        WEATHER_CODE_MAP.put(0, "晴朗");
        WEATHER_CODE_MAP.put(1, "主要晴朗");
        WEATHER_CODE_MAP.put(2, "部分多云");
        WEATHER_CODE_MAP.put(3, "阴天");
        WEATHER_CODE_MAP.put(45, "雾");
        WEATHER_CODE_MAP.put(48, "霾/雾");
        WEATHER_CODE_MAP.put(51, "小毛毛雨");
        WEATHER_CODE_MAP.put(53, "中毛毛雨");
        WEATHER_CODE_MAP.put(55, "大毛毛雨");
        WEATHER_CODE_MAP.put(56, "轻度冻毛毛雨");
        WEATHER_CODE_MAP.put(57, "重度冻毛毛雨");
        WEATHER_CODE_MAP.put(61, "小雨");
        WEATHER_CODE_MAP.put(63, "中雨");
        WEATHER_CODE_MAP.put(65, "大雨");
        WEATHER_CODE_MAP.put(66, "轻度冻雨");
        WEATHER_CODE_MAP.put(67, "重度冻雨");
        WEATHER_CODE_MAP.put(71, "小雪");
        WEATHER_CODE_MAP.put(73, "中雪");
        WEATHER_CODE_MAP.put(75, "大雪");
        WEATHER_CODE_MAP.put(77, "冰粒/霰");
        WEATHER_CODE_MAP.put(80, "小阵雨");
        WEATHER_CODE_MAP.put(81, "中阵雨");
        WEATHER_CODE_MAP.put(82, "大阵雨");
        WEATHER_CODE_MAP.put(85, "小阵雪");
        WEATHER_CODE_MAP.put(86, "大阵雪");
        WEATHER_CODE_MAP.put(95, "雷阵雨");
        WEATHER_CODE_MAP.put(96, "雷阵雨伴有轻度冰雹");
        WEATHER_CODE_MAP.put(99, "雷阵雨伴有重度冰雹");
    }

    /**
     * 查询指定城市的当前实时天气信息。
     *
     * @param location 城市或地区名称（如“北京”、“上海”、“东京”）
     * @return 格式化后的实时天气报告字符串
     */
    @Tool(name = "weather_query", description = "查询指定城市的当前实时天气信息，包括温度、体感温度、湿度、降水量、风速和天气状况描述")
    public String weatherQuery(String location) {
        log.info("开始查询城市天气，位置: {}", location);
        if (location == null || location.trim().isEmpty()) {
            return "请输入有效的城市名称进行天气查询。";
        }

        try {
            // 1. 调用 Geocoding API 解析经纬度，防止未设置 User-Agent 导致的 403 错误
            String geocodeUrl = UriComponentsBuilder.fromHttpUrl("https://geocoding-api.open-meteo.com/v1/search")
                    .queryParam("name", location)
                    .queryParam("count", 1)
                    .queryParam("language", "zh")
                    .toUriString();

            HttpHeaders headers = new HttpHeaders();
            headers.set("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<String> geocodeResponse = restTemplate.exchange(geocodeUrl, HttpMethod.GET, entity, String.class);
            JsonNode geocodeNode = objectMapper.readTree(geocodeResponse.getBody());

            if (!geocodeNode.has("results") || geocodeNode.path("results").isEmpty()) {
                return "未找到城市 '" + location + "' 的地理位置信息，请检查名称是否拼写正确。";
            }

            JsonNode cityInfo = geocodeNode.path("results").get(0);
            double latitude = cityInfo.path("latitude").asDouble();
            double longitude = cityInfo.path("longitude").asDouble();
            String cityName = cityInfo.path("name").asText();
            String country = cityInfo.path("country").asText();
            String admin1 = cityInfo.path("admin1").asText();

            // 2. 调用 Forecast API 查询实时天气
            String weatherUrl = UriComponentsBuilder.fromHttpUrl("https://api.open-meteo.com/v1/forecast")
                    .queryParam("latitude", latitude)
                    .queryParam("longitude", longitude)
                    .queryParam("current", "temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m")
                    .queryParam("timezone", "auto")
                    .toUriString();

            ResponseEntity<String> weatherResponse = restTemplate.exchange(weatherUrl, HttpMethod.GET, entity, String.class);
            JsonNode weatherNode = objectMapper.readTree(weatherResponse.getBody());

            if (!weatherNode.has("current")) {
                return "获取城市 '" + location + "' 的天气数据失败，请稍后重试。";
            }

            JsonNode current = weatherNode.path("current");
            double temp = current.path("temperature_2m").asDouble();
            int humidity = current.path("relative_humidity_2m").asInt();
            double apparentTemp = current.path("apparent_temperature").asDouble();
            double precipitation = current.path("precipitation").asDouble();
            int weatherCode = current.path("weather_code").asInt();
            double windSpeed = current.path("wind_speed_10m").asDouble();
            String time = current.path("time").asText();

            String weatherDesc = WEATHER_CODE_MAP.getOrDefault(weatherCode, "未知天气");

            // 格式化输出天气信息
            return String.format("城市: %s (%s, %s)\n" +
                            "当前天气: %s\n" +
                            "当前温度: %.1f°C (体感温度: %.1f°C)\n" +
                            "相对湿度: %d%%\n" +
                            "降水量: %.1f mm\n" +
                            "风速: %.1f km/h\n" +
                            "更新时间: %s",
                    cityName, admin1, country, weatherDesc, temp, apparentTemp, humidity, precipitation, windSpeed, time);

        } catch (Exception e) {
            log.error("查询天气信息时发生异常: {}", e.getMessage(), e);
            return "查询天气失败，发生系统异常: " + e.getMessage();
        }
    }
}
