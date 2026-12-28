package com.example.otpaccount.repository;

import com.example.otpaccount.domain.City;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CityRepository extends JpaRepository<City, Long> {

    List<City> findByStateIdOrderByNameAsc(Long stateId);

    Optional<City> findByIdAndStateId(Long id, Long stateId);

    List<City> findByCodeIsNullOrderByIdAsc();

    @Query("select c.code from City c where c.state.id = :stateId and c.code is not null")
    Set<String> findCodesByStateId(@Param("stateId") Long stateId);
}
