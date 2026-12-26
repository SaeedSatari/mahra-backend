package com.mahra.identity.infrastructure;

import com.mahra.identity.domain.User;
import com.mahra.identity.domain.UserRepository;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface SpringDataUserRepository extends Repository<User, UUID>, UserRepository {}
