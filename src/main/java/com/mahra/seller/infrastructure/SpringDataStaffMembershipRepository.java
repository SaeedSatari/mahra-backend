package com.mahra.seller.infrastructure;

import com.mahra.seller.domain.StaffMembership;
import com.mahra.seller.domain.StaffMembershipRepository;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface SpringDataStaffMembershipRepository extends Repository<StaffMembership, UUID>, StaffMembershipRepository {}
