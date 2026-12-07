package com.futuremedia.controllers;

import com.futuremedia.config.AccessCatalog;
import com.futuremedia.models.AccessRole;
import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.Department;
import com.futuremedia.services.AccessService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/access")
public class AccessController {

    @Autowired
    private AccessService accessService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<AccessCatalog.Item>>> catalog() {
        return ResponseEntity.ok(ApiResponse.ok("Access catalog", AccessCatalog.ALL));
    }

    @GetMapping("/departments")
    public ResponseEntity<ApiResponse<List<Department>>> departments() {
        return ResponseEntity.ok(ApiResponse.ok("Departments", accessService.departments()));
    }

    @PostMapping("/departments")
    public ResponseEntity<ApiResponse<Department>> createDepartment(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Department created",
                accessService.saveDepartment(null, body.get("name"), body.get("description"))));
    }

    @PutMapping("/departments/{id}")
    public ResponseEntity<ApiResponse<Department>> updateDepartment(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Department updated",
                accessService.saveDepartment(id, body.get("name"), body.get("description"))));
    }

    @DeleteMapping("/departments/{id}")
    public ResponseEntity<ApiResponse<Object>> deleteDepartment(@PathVariable Long id) {
        accessService.deleteDepartment(id);
        return ResponseEntity.ok(ApiResponse.ok("Department deleted"));
    }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<AccessRole>>> roles() {
        return ResponseEntity.ok(ApiResponse.ok("Roles", accessService.roles()));
    }

    @PostMapping("/roles")
    public ResponseEntity<ApiResponse<AccessRole>> createRole(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Role created", accessService.saveRole(
                null, text(body.get("name")), text(body.get("description")), stringList(body.get("permissions")))));
    }

    @PutMapping("/roles/{id}")
    public ResponseEntity<ApiResponse<AccessRole>> updateRole(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Role updated", accessService.saveRole(
                id, text(body.get("name")), text(body.get("description")), stringList(body.get("permissions")))));
    }

    @DeleteMapping("/roles/{id}")
    public ResponseEntity<ApiResponse<Object>> deleteRole(@PathVariable Long id) {
        accessService.deleteRole(id);
        return ResponseEntity.ok(ApiResponse.ok("Role deleted"));
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    @SuppressWarnings("unchecked")
    private Collection<String> stringList(Object value) {
        if (!(value instanceof Collection<?> collection)) {
            return List.of();
        }
        return collection.stream().map(String::valueOf).toList();
    }
}
