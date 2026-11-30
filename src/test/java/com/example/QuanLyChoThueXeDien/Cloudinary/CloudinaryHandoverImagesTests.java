package com.example.QuanLyChoThueXeDien.Cloudinary;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class CloudinaryHandoverImagesTests {
    private static final String BASE = "https://api.cloudinary.com/v1_1/test-cloud/image";
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final CloudinaryHandoverImages images = new CloudinaryHandoverImages(
            new CloudinaryConnection("test-cloud", "test-key", "test-secret", builder));

    @Test void uploadsToAutomaticallyCreatedOrderFolderWithoutOverwriting() throws Exception {
        server.expect(requestTo(BASE + "/upload"))
                .andExpect(content().string(containsString("asset_folder=handover-images%2Fdon-123")))
                .andExpect(content().string(containsString("overwrite=false")))
                .andRespond(request -> {
                    String publicId = formValue((MockClientHttpRequest) request, "public_id");
                    assertTrue(publicId.startsWith("handover-images/don-123/"));
                    assertDoesNotThrow(() -> UUID.fromString(publicId.substring(publicId.lastIndexOf('/') + 1)));
                    return withSuccess("""
                        {"public_id":"%s","asset_folder":"handover-images/don-123","type":"upload"}
                        """.formatted(publicId), MediaType.APPLICATION_JSON).createResponse(request);
                });
        assertEquals(1, images.uploadImages(123, List.of(png())).size());
        server.verify();
    }

    @Test void noSelectionNeedsNoCloudinaryRequest() {
        assertTrue(images.uploadImages(123, null).isEmpty());
        assertTrue(images.uploadImages(123, List.of(new MockMultipartFile("handoverImages", "", "application/octet-stream", new byte[0]))).isEmpty());
        server.verify();
    }

    @Test void rejectsInvalidBatchBeforeUploadingAnyImage() throws Exception {
        var fake = new MockMultipartFile("handoverImages", "fake.png", "image/png", "<html>fake</html>".getBytes());
        assertThrows(IllegalArgumentException.class, () -> images.uploadImages(123, List.of(png(), fake)));
        assertThrows(IllegalArgumentException.class, () -> images.uploadImages(123, Collections.nCopies(11, png())));
        assertThrows(IllegalArgumentException.class, () -> images.uploadImages(123, List.of(
                new MockMultipartFile("handoverImages", "empty.png", "image/png", new byte[0]))));
        server.verify();
    }

    @Test void failedUploadCleansOnlyItsOwnPublicId() throws Exception {
        List<String> attempted = new ArrayList<>();
        server.expect(requestTo(BASE + "/upload")).andRespond(request -> {
            attempted.add(formValue((MockClientHttpRequest) request, "public_id"));
            return withStatus(HttpStatus.BAD_GATEWAY).createResponse(request);
        });
        server.expect(requestTo(BASE + "/destroy")).andExpect(request ->
                assertEquals(attempted.getFirst(), formValue((MockClientHttpRequest) request, "public_id")))
                .andRespond(withSuccess("{\"result\":\"ok\"}", MediaType.APPLICATION_JSON));
        assertThrows(IllegalArgumentException.class, () -> images.uploadImages(123, List.of(png())));
        server.verify();
    }

    @Test void forbiddenUploadExplainsMissingPermissionsWithoutLeakingResponse() throws Exception {
        server.expect(requestTo(BASE + "/upload"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"Request forbidden due to missing permissions (actions=[create]); test-secret\"}}"));
        server.expect(requestTo(BASE + "/destroy"))
                .andRespond(withSuccess("{\"result\":\"not found\"}", MediaType.APPLICATION_JSON));

        var error = assertThrows(IllegalArgumentException.class, () -> images.uploadImages(14, List.of(png())));
        assertTrue(error.getMessage().contains("HTTP 403"));
        assertTrue(error.getMessage().contains("quyền tạo/upload ảnh"));
        assertFalse(error.getMessage().contains("test-secret"));
        server.verify();
    }

    private static String formValue(MockClientHttpRequest request, String name) {
        return Arrays.stream(request.getBodyAsString().split("&")).filter(pair -> pair.startsWith(name + "="))
                .map(pair -> URLDecoder.decode(pair.substring(name.length() + 1), StandardCharsets.UTF_8))
                .findFirst().orElseThrow();
    }

    private static MockMultipartFile png() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);
        return new MockMultipartFile("handoverImages", "car.png", "image/png", output.toByteArray());
    }
}
