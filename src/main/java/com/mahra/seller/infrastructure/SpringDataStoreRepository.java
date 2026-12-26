package com.mahra.seller.infrastructure;

import com.mahra.seller.domain.Store;
import com.mahra.seller.domain.StoreRepository;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface SpringDataStoreRepository extends Repository<Store, UUID>, StoreRepository {}
