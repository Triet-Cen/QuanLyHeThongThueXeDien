package com.example.QuanLyChoThueXeDien.search.services;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tìm mẫu xe bằng từ khóa tự do: bỏ dấu, hiểu "N chỗ", đổi từ đồng nghĩa về từ chuẩn. Không đụng DB. */
public final class VehicleKeywordMatcher {

    // shortcut: từ điển đồng nghĩa viết cứng trong code; khi cần admin tự thêm từ thì mới chuyển sang bảng DB.
    private static final Map<String, List<String>> SYNONYMS = Map.of(
            "suv", List.of("gam cao", "crossover"),
            "mpv", List.of("da dung", "minivan", "dong nguoi", "nhom ban"),
            "sedan", List.of("xe con", "4 cua", "cong so"),
            "hatchback", List.of("co nho", "xe nho", "do thi", "xe mini"),
            "vinfast", List.of("vin"),
            "byd", List.of("bi y di"),
            "xe", List.of("phuong tien", "xe hoi"),
            "gia dinh", List.of("family"),
            "the thao", List.of("sport", "sports")
    );
    private static final Set<String> STOP_WORDS = Set.of("xe", "o", "to", "oto", "dien", "thue", "can", "tim", "loai", "mau",
            "electric", "car", "cars", "vehicle", "vehicles", "ev", "auto", "rent", "rental", "a", "an", "the", "for");
    private static final Pattern SEATS = Pattern.compile("(\\d+)\\s*(cho|ghe|nguoi|seater|seats|seat)");

    private VehicleKeywordMatcher() {}

    public static boolean matches(VehicleModel model, String keyword) {
        if (keyword == null || keyword.isBlank()) return true;
        String query = normalize(keyword);

        Matcher seats = SEATS.matcher(query);
        if (seats.find()) {
            if (!String.valueOf(model.getSeatCount()).equals(seats.group(1))) return false;
            query = seats.replaceAll(" ");
        }
        for (var entry : SYNONYMS.entrySet()) {
            for (String phrase : entry.getValue()) query = (" " + query + " ").replace(" " + phrase + " ", " " + entry.getKey() + " ");
        }

        String text = normalize(String.join(" ", model.getModelName(), model.getBrand(),
                model.getCategory().getCategoryName(), String.valueOf(model.getDescription())));
        // Mọi từ có nghĩa còn lại đều phải có trong tên/hãng/loại/mô tả của mẫu xe.
        return Arrays.stream(query.trim().split("\\s+"))
                .filter(w -> !w.isBlank() && !STOP_WORDS.contains(w))
                .allMatch(text::contains);
    }

    static String normalize(String s) {
        return Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd')
                .replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }
}
