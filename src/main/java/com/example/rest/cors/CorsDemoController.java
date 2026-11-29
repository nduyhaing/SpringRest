package com.example.rest.cors;

import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 9: {@code @CrossOrigin} – cấu hình CORS ở mức controller/method.
 *
 * <pre>
 * curl -i localhost:18082/api/cors/public  -H "Origin: http://localhost:3000"          ⇒ có Access-Control-Allow-Origin
 * curl -i localhost:18082/api/cors/partner -H "Origin: https://partner.example.com"    ⇒ có (nhờ @CrossOrigin)
 * curl -i localhost:18082/api/cors/public  -H "Origin: https://partner.example.com"    ⇒ 403 Invalid CORS request
 * </pre>
 */
@RestController
@RequestMapping("/api/cors")
public class CorsDemoController {

    /** Chỉ theo cấu hình toàn cục ({@link CorsConfig}). */
    @GetMapping("/public")
    public Map<String, String> publicData() {
        return Map.of("message", "Dữ liệu cho frontend nội bộ (localhost:3000)");
    }

    /** Thêm origin của đối tác cho riêng endpoint này (gộp với cấu hình toàn cục). */
    @CrossOrigin(origins = "https://partner.example.com", methods = RequestMethod.GET, maxAge = 600)
    @GetMapping("/partner")
    public Map<String, String> partnerData() {
        return Map.of("message", "Dữ liệu chia sẻ cho partner.example.com");
    }
}
