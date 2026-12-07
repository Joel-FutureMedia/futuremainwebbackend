package com.futuremedia.repositories;

import com.futuremedia.models.AccessRole;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccessRoleRepository extends JpaRepository<AccessRole, Long> {
    boolean existsByNameIgnoreCase(String name);
}
