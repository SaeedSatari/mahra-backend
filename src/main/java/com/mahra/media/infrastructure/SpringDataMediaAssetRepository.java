package com.mahra.media.infrastructure;

import com.mahra.media.domain.MediaAsset;
import com.mahra.media.domain.MediaAssetRepository;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface SpringDataMediaAssetRepository extends Repository<MediaAsset, UUID>, MediaAssetRepository {}
