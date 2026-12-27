# ADR 0010: Media upload pipeline
Status: accepted
Flow: initUpload (DB row + presigned PUT with signed content-type and length) -> client uploads directly to storage -> complete: HEAD size check, read, magic-byte type detection, malware-scan port, decode images (dimension and pixel limits before decoding), write metadata-free JPEG variants (thumb 400px, large 1600px).
Only variants are shown publicly; originals (may carry EXIF/GPS) are served only to the owner and administrators. All access is by short-lived presigned GET URLs; the bucket stays private.
Limitations: JPEG/PNG images and PDF documents only (WebP arrives with virtual placement); no video yet; the malware scanner is a documented placeholder; orphaned uploads are not yet cleaned up (Phase 7 job).
Storage I/O never runs inside database transactions.
