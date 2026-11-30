package com.example.QuanLyChoThueXeDien.Cloudinary;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;

/** Cấu hình kết nối và chữ ký dùng chung cho ảnh GPLX và ảnh giao xe. */
@Component
public class CloudinaryConnection {
    private final String apiKey;
    private final String apiSecret;
    private final boolean configured;
    private final RestClient client;

    @Autowired
    public CloudinaryConnection(@Value("${CLOUDINARY_CLOUD_NAME:}") String cloudName,
                                @Value("${CLOUDINARY_API_KEY:${API_KEY:}}") String apiKey,
                                @Value("${CLOUDINARY_API_SECRET:${API_SECRET:}}") String apiSecret) {
        this(cloudName, apiKey, apiSecret, restClientBuilder());
    }

    CloudinaryConnection(String cloudName, String apiKey, String apiSecret, RestClient.Builder builder) {
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
        configured = cloudName.matches("[a-z0-9_-]+") && !apiKey.isBlank() && !apiSecret.isBlank();
        client = builder.baseUrl("https://api.cloudinary.com/v1_1/" + (configured ? cloudName : "")).build();
    }

    private static RestClient.Builder restClientBuilder() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        return RestClient.builder().requestFactory(factory);
    }

    boolean isConfigured() {
        return configured;
    }

    RestClient client() {
        return client;
    }

    MultiValueMap<String, String> sign(Map<String, String> parameters) {
        String payload = parameters.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + entry.getValue()).collect(Collectors.joining("&"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((payload + apiSecret).getBytes(StandardCharsets.UTF_8));
            var signed = new LinkedMultiValueMap<String, String>();
            parameters.forEach(signed::add);
            signed.add("api_key", apiKey);
            signed.add("signature", HexFormat.of().formatHex(digest));
            return signed;
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
