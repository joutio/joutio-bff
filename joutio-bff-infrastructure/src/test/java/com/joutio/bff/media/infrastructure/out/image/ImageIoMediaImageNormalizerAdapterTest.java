package com.joutio.bff.media.infrastructure.out.image;

import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaFormat;
import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.infrastructure.config.MediaProperties;
import com.joutio.bff.shared.domain.exception.BffError;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageIoMediaImageNormalizerAdapterTest {

    private final ImageIoMediaImageNormalizerAdapter normalizer = new ImageIoMediaImageNormalizerAdapter(properties(100, 5));

    @Test
    void shrinksOpaqueImagesToJpegWithinMaxDimension() throws IOException {
        MediaImage image = normalizer.normalize(new MediaFile(image("png", 400, 200, false)));

        assertThat(image.dimensions().width()).isEqualTo(100);
        assertThat(image.dimensions().height()).isEqualTo(50);
        assertThat(image.format()).isEqualTo(MediaFormat.JPEG);
        assertThat(ImageIO.read(new java.io.ByteArrayInputStream(image.content()))).isNotNull();
    }

    @Test
    void keepsSmallImagesUntouchedInSize() throws IOException {
        MediaImage image = normalizer.normalize(new MediaFile(image("png", 80, 40, false)));

        assertThat(image.dimensions().width()).isEqualTo(80);
        assertThat(image.dimensions().height()).isEqualTo(40);
        assertThat(image.format()).isEqualTo(MediaFormat.JPEG);
    }

    @Test
    void preservesTransparencyAsPng() throws IOException {
        MediaImage image = normalizer.normalize(new MediaFile(image("png", 20, 20, true)));

        assertThat(image.format()).isEqualTo(MediaFormat.PNG);
    }

    @Test
    void rejectsUnsupportedFormats() throws IOException {
        assertThatThrownBy(() -> normalizer.normalize(new MediaFile(image("gif", 20, 20, false))))
                .is(problem(BffError.MEDIA_UNSUPPORTED_FORMAT));
    }

    @Test
    void rejectsNonImageContent() {
        assertThatThrownBy(() -> normalizer.normalize(new MediaFile("pas une image".getBytes())))
                .is(problem(BffError.MEDIA_UNSUPPORTED_FORMAT));
    }

    @Test
    void rejectsDimensionsBeyondInputGuard() throws IOException {
        ImageIoMediaImageNormalizerAdapter guarded = new ImageIoMediaImageNormalizerAdapter(properties(100, 5, 150));

        assertThatThrownBy(() -> guarded.normalize(new MediaFile(image("png", 200, 10, false))))
                .is(problem(BffError.MEDIA_INVALID_IMAGE));
    }

    private static byte[] image(String format, int width, int height, boolean alpha) throws IOException {
        int type = alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage buffered = new BufferedImage(width, height, type);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(buffered, format, bytes);
        return bytes.toByteArray();
    }

    private static MediaProperties properties(int maxDimension, int maxMegabytes) {
        return properties(maxDimension, maxMegabytes, 8000);
    }

    private static MediaProperties properties(int maxDimension, int maxMegabytes, int maxInputDimension) {
        return new MediaProperties(
                "https://media.example.test/joutio-media/",
                new MediaProperties.S3("http://localhost:9000", "us-east-1", "joutio-media", "key", "secret", true),
                DataSize.ofMegabytes(maxMegabytes),
                maxDimension,
                maxInputDimension,
                40_000_000L,
                0.85,
                200,
                DataSize.ofMegabytes(100),
                true);
    }
}
