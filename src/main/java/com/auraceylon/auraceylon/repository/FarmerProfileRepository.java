package com.auraceylon.auraceylon.repository;

import com.auraceylon.auraceylon.entity.FarmerProfile;
import com.auraceylon.auraceylon.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerProfileRepository extends JpaRepository<FarmerProfile, Long> {
    Optional<FarmerProfile> findByUser(User user);
    boolean existsByUser(User user);
    List<FarmerProfile> findByIsApprovedFalseOrderByCreatedAtDesc();
    List<FarmerProfile> findAllByOrderByCreatedAtDesc();
}