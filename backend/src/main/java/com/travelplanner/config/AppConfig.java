package com.travelplanner.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.ai.AiJson;
import com.travelplanner.ai.GeminiJsonClient;
import com.travelplanner.destination.client.CoverImageClient;
import com.travelplanner.destination.client.CreditMeter;
import com.travelplanner.destination.client.DemoClients;
import com.travelplanner.destination.client.GeoapifyGeocodingClient;
import com.travelplanner.destination.client.GeoapifyPlacesClient;
import com.travelplanner.destination.client.GeocodingClient;
import com.travelplanner.destination.client.OpenMeteoClient;
import com.travelplanner.destination.client.PlacesClient;
import com.travelplanner.destination.client.UnsplashClient;
import com.travelplanner.destination.client.WeatherClient;
import com.travelplanner.itinerary.service.GeminiItineraryService;
import com.travelplanner.itinerary.service.ItineraryAi;
import com.travelplanner.destination.service.DestinationService;
import com.travelplanner.tiktok.TikTokService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.client.support.HttpRequestWrapper;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;

/**
 * Tạo các client gọi API ngoài. Thiếu key của nguồn nào thì nguồn đó chạy bản demo,
 * ứng dụng vẫn khởi động bình thường.
 */
@Configuration
public class AppConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);
    private final AppProperties props;

    public AppConfig(AppProperties props) {
        this.props = props;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(props.corsOrigins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PATCH", "DELETE")
                .allowedHeaders("*")
                .exposedHeaders("X-Cache", "Retry-After");
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    public static RestClient.Builder http(Duration readTimeout) {
        return http(Duration.ofSeconds(5), readTimeout);
    }

    public static RestClient.Builder http(Duration connectTimeout, Duration readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        return RestClient.builder().requestFactory(factory);
    }

    /** Geoapify nhận key qua tham số apiKey; thêm vào mọi request để client khỏi lặp lại. */
    private static ClientHttpRequestInterceptor apiKeyParam(String key) {
        return (request, body, execution) -> execution.execute(new HttpRequestWrapper(request) {
            @Override
            public URI getURI() {
                return UriComponentsBuilder.fromUri(request.getURI()).queryParam("apiKey", key).build(true).toUri();
            }
        }, body);
    }

    private RestClient geoapify() {
        return http(Duration.ofSeconds(15))
                .baseUrl(props.geoapify().baseUrl())
                .requestInterceptor(apiKeyParam(props.geoapify().apiKey()))
                .build();
    }

    @Bean
    public GeocodingClient geocodingClient(CreditMeter meter) {
        if (!props.geoapify().enabled()) {
            log.warn("Chưa có GEOAPIFY_API_KEY: chạy chế độ DEMO (dữ liệu mẫu Đà Lạt)");
            return new DemoClients.Geocoding();
        }
        return new GeoapifyGeocodingClient(geoapify(), meter);
    }

    @Bean
    public PlacesClient placesClient(CreditMeter meter) {
        if (!props.geoapify().enabled()) return new DemoClients.Places();
        log.info("Nguồn địa điểm: Geoapify Places API");
        return new GeoapifyPlacesClient(geoapify(), props.geoapify(), meter);
    }

    @Bean
    public WeatherClient weatherClient(Clock clock) {
        RestClient forecast = http(Duration.ofSeconds(3), Duration.ofSeconds(5))
                .baseUrl("https://api.open-meteo.com")
                .build();
        RestClient archive = http(Duration.ofSeconds(3), Duration.ofSeconds(4))
                .baseUrl("https://archive-api.open-meteo.com")
                .build();
        return new OpenMeteoClient(forecast, archive, clock);
    }

    @Bean
    public ItineraryAi itineraryAi(ObjectMapper mapper) {
        if (!props.gemini().enabled()) {
            log.warn("Chưa có GEMINI_API_KEY/GEMINI_MODEL: lịch trình được ghép theo quy tắc");
            return new ItineraryAi.Disabled();
        }
        log.info("Lịch trình AI: Gemini, model {}", props.gemini().model());
        return new GeminiItineraryService(http(Duration.ofSeconds(props.gemini().timeoutSeconds()))
                .baseUrl(props.gemini().baseUrl())
                .defaultHeader("x-goog-api-key", props.gemini().apiKey())
                .build(), props.gemini(), mapper);
    }

    /** AI cho các tính năng nhỏ: hỏi gu, đồ cần mang, đọc caption TikTok. Dùng chung key với lịch trình. */
    @Bean
    public AiJson aiJson() {
        if (!props.gemini().enabled()) return new AiJson.Disabled();
        return new GeminiJsonClient(http(Duration.ofSeconds(props.gemini().timeoutSeconds()))
                .baseUrl(props.gemini().baseUrl())
                .defaultHeader("x-goog-api-key", props.gemini().apiKey())
                .build(), props.gemini().model());
    }

    /** oEmbed công khai của TikTok: chỉ đọc tiêu đề, tác giả, ảnh thu nhỏ của video. */
    @Bean
    public TikTokService tikTokService(DestinationService destinations, AiJson ai, ObjectMapper mapper) {
        return new TikTokService(http(Duration.ofSeconds(8)).baseUrl("https://www.tiktok.com").build(), destinations, ai, mapper);
    }

    @Bean
    public CoverImageClient coverImageClient() {
        if (!props.unsplash().enabled()) return new DemoClients.NoCover();
        return new UnsplashClient(http(Duration.ofSeconds(3), Duration.ofSeconds(5))
                .baseUrl("https://api.unsplash.com")
                .defaultHeader("Authorization", "Client-ID " + props.unsplash().accessKey())
                .defaultHeader("Accept-Version", "v1")
                .build());
    }
}
