package com.futuremedia.repositories;

import com.futuremedia.models.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, String> {
    List<PasswordResetToken> findByUserIdAndUsedFalse(Long userId);
}
