package com.ejudiciary.user;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ejudiciary.security.CurrentUserProvider;
import com.ejudiciary.user.dto.ChangeRoleRequest;
import com.ejudiciary.user.dto.CreateUserRequest;
import com.ejudiciary.user.dto.UpdateUserRequest;
import com.ejudiciary.user.dto.UserResponse;

import jakarta.validation.Valid;

/** UC-12 Manage Users and Roles (ADMIN only). HTTP only: all rules are in UserService. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService service;
    private final CurrentUserProvider currentUser;

    public UserController(UserService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<UserResponse> list(@RequestParam(name = "role", required = false) String role) {
        return service.list(role, currentUser.get());
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, currentUser.get()));
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable("id") Long id, @Valid @RequestBody UpdateUserRequest request) {
        return service.update(id, request, currentUser.get());
    }

    @PatchMapping("/{id}/role")
    public UserResponse changeRole(@PathVariable("id") Long id, @Valid @RequestBody ChangeRoleRequest request) {
        return service.changeRole(id, request, currentUser.get());
    }

    @PatchMapping("/{id}/deactivate")
    public UserResponse deactivate(@PathVariable("id") Long id) {
        return service.deactivate(id, currentUser.get());
    }
}
