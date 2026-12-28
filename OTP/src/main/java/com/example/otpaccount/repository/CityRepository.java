package com.example.otpaccount.repository;

import com.example.otpaccount.domain.City;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CityRepository extends JpaRepository<City, Long> {

    List<City> findByStateIdOrderByNameAsc(Long stateId);

    Optional<City> findByIdAndStateId(Long id, Long stateId);
}
