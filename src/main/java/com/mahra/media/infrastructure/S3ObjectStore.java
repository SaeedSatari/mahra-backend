package com.mahra.media.infrastructure;

import com.mahra.media.application.ObjectStore;
import com.mahra.shared.infrastructure.MahraProperties;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Component
class S3ObjectStore implements ObjectStore {
    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;

    S3ObjectStore(S3Client s3, S3Presigner presigner, MahraProperties props) {
        this.s3 = s3;
        this.presigner = presigner;
        this.bucket = props.storage().bucket();
    }

    @Override
    public PresignedUpload presignPut(String key, String contentType, long size, Duration ttl) {
        // Content-Type and Content-Length are part of the signature: the client must send exactly what was declared.
        PutObjectRequest put = PutObjectRequest.builder().bucket(bucket).key(key)
                .contentType(contentType).contentLength(size).build();
        var presigned = presigner.presignPutObject(r -> r.signatureDuration(ttl).putObjectRequest(put));
        Map<String, String> headers = new LinkedHashMap<>();
        presigned.signedHeaders().forEach((name, values) -> {
            if (!name.equalsIgnoreCase("host") && !values.isEmpty()) {
                headers.put(name, values.get(0));
            }
        });
        return new PresignedUpload(presigned.url().toString(), headers);
    }

    @Override
    public String presignGet(String key, Duration ttl, String downloadFilename) {
        GetObjectRequest.Builder get = GetObjectRequest.builder().bucket(bucket).key(key);
        if (downloadFilename != null) {
            get.responseContentDisposition("attachment; filename=\"" + downloadFilename + "\"");
        }
        GetObjectRequest request = get.build();
        return presigner.presignGetObject(r -> r.signatureDuration(ttl).getObjectRequest(request)).url().toString();
    }

    @Override
    public Optional<ObjectMeta> head(String key) {
        try {
            var h = s3.headObject(b -> b.bucket(bucket).key(key));
            return Optional.of(new ObjectMeta(h.contentLength(), h.contentType()));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public byte[] read(String key) {
        return s3.getObjectAsBytes(b -> b.bucket(bucket).key(key)).asByteArray();
    }

    @Override
    public void put(String key, byte[] data, String contentType) {
        s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(data));
    }

    @Override
    public void delete(String key) {
        s3.deleteObject(b -> b.bucket(bucket).key(key));
    }
}
