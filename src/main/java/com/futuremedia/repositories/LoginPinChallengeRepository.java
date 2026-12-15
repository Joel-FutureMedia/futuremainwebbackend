package com.futuremedia.repositories;

import com.futuremedia.models.LoginPinChallenge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoginPinChallengeRepository extends JpaRepository<LoginPinChallenge, String> {
    List<LoginPinChallenge> findByUserIdAndUsedFalse(Long userId);
}
