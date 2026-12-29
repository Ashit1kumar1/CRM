package com.example.otpaccount.repository;

import com.example.otpaccount.domain.IntegrationSyncState;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationSyncStateRepository extends JpaRepository<IntegrationSyncState, String> {
}
