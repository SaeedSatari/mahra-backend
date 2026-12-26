package com.mahra.seller.infrastructure;

import com.mahra.seller.domain.SellerOrganization;
import com.mahra.seller.domain.SellerOrganizationRepository;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface SpringDataSellerOrganizationRepository extends Repository<SellerOrganization, UUID>, SellerOrganizationRepository {}
