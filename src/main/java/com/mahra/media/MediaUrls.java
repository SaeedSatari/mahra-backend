package com.mahra.media;

/**
 * Short-lived signed URLs. thumb/large exist for images only (metadata-stripped variants, safe for public pages);
 * download is the original file and must only be shown to the owner or administrators.
 */
public record MediaUrls(String thumb, String large, String download) {}
