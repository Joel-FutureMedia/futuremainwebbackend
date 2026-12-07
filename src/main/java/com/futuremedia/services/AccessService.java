package com.futuremedia.services;

import com.futuremedia.config.AccessCatalog;
import com.futuremedia.models.AccessRole;
import com.futuremedia.models.BadRequestException;
import com.futuremedia.models.Department;
import com.futuremedia.models.ResourceNotFoundException;
import com.futuremedia.repositories.AccessRoleRepository;
import com.futuremedia.repositories.DepartmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class AccessService {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    public List<Department> departments() {
        return departmentRepository.findAll();
    }

    public Department saveDepartment(Long id, String name, String description) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Department name is required");
        }
        Department department = id == null ? new Department() : departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        String clean = name.trim();
        if (departmentRepository.existsByNameIgnoreCase(clean) && (department.getId() == null || !clean.equalsIgnoreCase(department.getName()))) {
            throw new BadRequestException("A department with that name already exists");
        }
        department.setName(clean);
        department.setDescription(description == null ? null : description.trim());
        return departmentRepository.save(department);
    }

    public void deleteDepartment(Long id) {
        if (!departmentRepository.existsById(id)) {
            throw new ResourceNotFoundException("Department not found");
        }
        departmentRepository.deleteById(id);
    }

    public List<AccessRole> roles() {
        return accessRoleRepository.findAll();
    }

    public AccessRole saveRole(Long id, String name, String description, Collection<String> permissions) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Role name is required");
        }
        AccessRole role = id == null ? new AccessRole() : accessRoleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
        String clean = name.trim();
        if (accessRoleRepository.existsByNameIgnoreCase(clean) && (role.getId() == null || !clean.equalsIgnoreCase(role.getName()))) {
            throw new BadRequestException("A role with that name already exists");
        }
        role.setName(clean);
        role.setDescription(description == null ? null : description.trim());
        Set<String> next = new HashSet<>();
        if (permissions != null) {
            for (String key : permissions) {
                if (AccessCatalog.known(key)) {
                    next.add(key);
                }
            }
        }
        if (role.getPermissions() == null) {
            role.setPermissions(new HashSet<>());
        }
        role.getPermissions().clear();
        role.getPermissions().addAll(next);
        return accessRoleRepository.save(role);
    }

    public void deleteRole(Long id) {
        if (!accessRoleRepository.existsById(id)) {
            throw new ResourceNotFoundException("Role not found");
        }
        accessRoleRepository.deleteById(id);
    }
}
