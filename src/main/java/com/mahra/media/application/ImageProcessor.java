package com.mahra.media.application;

/** Port: validates by actually decoding the image, and produces metadata-free display variants. */
public interface ImageProcessor {
    record ProcessedImage(int width, int height, byte[] thumb, byte[] large) {}

    /** @throws InvalidImageException if the data is not a decodable image or exceeds the configured limits */
    ProcessedImage process(byte[] data);

    class InvalidImageException extends RuntimeException {
        public InvalidImageException(String message) {
            super(message);
        }
    }
}
