package com.example.otpaccount.web;

import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.StateRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/states")
@Tag(name = "Locations", description = "States and cities a customer can choose at registration (from the database)")
public class LocationController {

    public record Option(Long id, String name) {
    }

    private final StateRepository stateRepository;
    private final CityRepository cityRepository;

    public LocationController(StateRepository stateRepository, CityRepository cityRepository) {
        this.stateRepository = stateRepository;
        this.cityRepository = cityRepository;
    }

    @GetMapping
    @Operation(summary = "List states",
            description = "Values for the optional stateId field of POST /api/registrations, sorted by name.")
    public List<Option> states() {
        return stateRepository.findAllByOrderByNameAsc().stream().map(s -> new Option(s.getId(), s.getName()))
                .toList();
    }

    @GetMapping("/{stateId}/cities")
    @Operation(summary = "List the cities of a state",
            description = "Values for the optional cityId field of POST /api/registrations, sorted by name. "
                    + "Empty for an unknown state.")
    public List<Option> cities(@PathVariable Long stateId) {
        return cityRepository.findByStateIdOrderByNameAsc(stateId).stream()
                .map(c -> new Option(c.getId(), c.getName())).toList();
    }
}
