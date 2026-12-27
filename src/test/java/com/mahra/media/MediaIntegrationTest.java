package com.mahra.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mahra.support.CatalogTestSupport;
import java.io.ByteArrayInputStream;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import software.amazon.awssdk.services.s3.model.S3Exception;

class MediaIntegrationTest extends CatalogTestSupport {

    @Test
    void sellerUploadsAnImageAndGetsMetadataFreeVariants() throws Exception {
        Seller seller = newSeller();
        String mediaId = uploadMedia(seller.token(), "LISTING_IMAGE", "image/jpeg", jpeg(1000, 700));

        var view = call(HttpMethod.GET, "/api/v1/media/" + mediaId, null, seller.token()).getBody();
        assertThat(view).containsEntry("status", "READY").containsEntry("width", 1000).containsEntry("height", 700);
        @SuppressWarnings("unchecked")
        Map<String, Object> urls = (Map<String, Object>) view.get("urls");
        assertThat(urls.get("thumb")).isNotNull();
        assertThat(urls.get("large")).isNotNull();

        String prefix = objectPrefix(mediaId);
        byte[] thumb = s3.getObjectAsBytes(b -> b.bucket(BUCKET).key(prefix + "/thumb.jpg")).asByteArray();
        var thumbImage = ImageIO.read(new ByteArrayInputStream(thumb));
        assertThat(Math.max(thumbImage.getWidth(), thumbImage.getHeight())).isLessThanOrEqualTo(400);
        byte[] large = s3.getObjectAsBytes(b -> b.bucket(BUCKET).key(prefix + "/large.jpg")).asByteArray();
        assertThat(ImageIO.read(new ByteArrayInputStream(large)).getWidth()).isEqualTo(1000);
    }

    @Test
    void completingTwiceIsIdempotent() {
        Seller seller = newSeller();
        String mediaId = uploadImage(seller.token());
        assertThat(complete(seller.token(), mediaId).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void customersCannotUploadListingMedia() {
        String customer = accessToken(uniqueEmail());
        assertThat(initUpload(customer, "LISTING_IMAGE", "image/jpeg", 1000).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void unsupportedTypesAndOversizedFilesAreRejectedAtInit() {
        Seller seller = newSeller();
        var gif = initUpload(seller.token(), "LISTING_IMAGE", "image/gif", 1000);
        assertThat(gif.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(gif.getBody()).containsEntry("code", "UNSUPPORTED_MEDIA_TYPE");
        var big = initUpload(seller.token(), "LISTING_IMAGE", "image/jpeg", 16L * 1024 * 1024);
        assertThat(big.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(big.getBody()).containsEntry("code", "FILE_TOO_LARGE");
        var pdfAsImage = initUpload(seller.token(), "LISTING_IMAGE", "application/pdf", 1000);
        assertThat(pdfAsImage.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void completeFailsWhenNothingWasUploaded() {
        Seller seller = newSeller();
        String mediaId = (String) initUpload(seller.token(), "LISTING_IMAGE", "image/jpeg", 1000).getBody().get("mediaId");
        var res = complete(seller.token(), mediaId);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(res.getBody()).containsEntry("code", "UPLOAD_NOT_FOUND");
    }

    @Test
    void fileWhoseContentDoesNotMatchItsDeclaredTypeIsRejectedAndDeleted() {
        Seller seller = newSeller();
        byte[] notAnImage = "<html>definitely not a jpeg</html>".getBytes();
        String mediaId = (String) initUpload(seller.token(), "LISTING_IMAGE", "image/jpeg", notAnImage.length)
                .getBody().get("mediaId");
        putObject(mediaId, "image/jpeg", notAnImage);

        var res = complete(seller.token(), mediaId);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(res.getBody()).containsEntry("code", "CONTENT_MISMATCH");
        assertThat(call(HttpMethod.GET, "/api/v1/media/" + mediaId, null, seller.token()).getBody())
                .containsEntry("status", "FAILED");
        String key = objectPrefix(mediaId) + "/original";
        assertThatThrownBy(() -> s3.headObject(b -> b.bucket(BUCKET).key(key))).isInstanceOf(S3Exception.class);
    }

    @Test
    void imageWithValidHeaderButCorruptBodyIsRejected() {
        Seller seller = newSeller();
        byte[] corrupt = new byte[2048];
        corrupt[0] = (byte) 0xFF;
        corrupt[1] = (byte) 0xD8;
        corrupt[2] = (byte) 0xFF;
        String mediaId = (String) initUpload(seller.token(), "LISTING_IMAGE", "image/jpeg", corrupt.length)
                .getBody().get("mediaId");
        putObject(mediaId, "image/jpeg", corrupt);
        var res = complete(seller.token(), mediaId);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(res.getBody()).containsEntry("code", "INVALID_IMAGE");
    }

    @Test
    void sizeMustMatchTheDeclaration() {
        Seller seller = newSeller();
        byte[] actual = jpeg(300, 200);
        String mediaId = (String) initUpload(seller.token(), "LISTING_IMAGE", "image/jpeg", actual.length + 500)
                .getBody().get("mediaId");
        putObject(mediaId, "image/jpeg", actual);
        var res = complete(seller.token(), mediaId);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(res.getBody()).containsEntry("code", "SIZE_MISMATCH");
    }

    @Test
    void pdfDocumentsAreAcceptedAsPrivateFilesWithoutVariants() {
        Seller seller = newSeller();
        String mediaId = uploadMedia(seller.token(), "LISTING_DOCUMENT", "application/pdf", PDF);
        @SuppressWarnings("unchecked")
        Map<String, Object> urls = (Map<String, Object>) call(HttpMethod.GET, "/api/v1/media/" + mediaId, null,
                seller.token()).getBody().get("urls");
        assertThat(urls.get("download")).isNotNull();
        assertThat(urls.get("thumb")).isNull();
    }

    @Test
    void otherUsersCannotReadCompleteOrDeleteSomeoneElsesMedia() {
        Seller owner = newSeller();
        Seller other = newSeller();
        String mediaId = uploadImage(owner.token());
        assertThat(call(HttpMethod.GET, "/api/v1/media/" + mediaId, null, other.token()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(complete(other.token(), mediaId).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.DELETE, "/api/v1/media/" + mediaId, null, other.token()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unattachedMediaCanBeDeleted() {
        Seller seller = newSeller();
        String mediaId = uploadImage(seller.token());
        String key = objectPrefix(mediaId) + "/original";
        assertThat(call(HttpMethod.DELETE, "/api/v1/media/" + mediaId, null, seller.token()).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThatThrownBy(() -> s3.headObject(b -> b.bucket(BUCKET).key(key))).isInstanceOf(S3Exception.class);
    }
}
