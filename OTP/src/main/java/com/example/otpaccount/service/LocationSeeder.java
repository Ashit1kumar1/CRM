package com.example.otpaccount.service;

import com.example.otpaccount.domain.City;
import com.example.otpaccount.domain.State;
import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.StateRepository;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fills the {@code states} and {@code cities} tables from {@code app.locations.seed-file} the first time the app
 * starts against an empty database. After that the tables are the source of truth: add, rename or remove rows
 * with SQL and the registration form picks them up on its next load.
 * <p>
 * On every start, states and cities without an application-number code get one: a state uses the code from the
 * seed file when it has one, anything else gets a code from {@link LocationCodes}.
 */
@Component
public class LocationSeeder implements ApplicationRunner {

    private static final Logger log = LogManager.getLogger(LocationSeeder.class);

    record SeedState(String state, String code, List<String> cities) {
    }

    private final StateRepository stateRepository;
    private final CityRepository cityRepository;
    private final LocationCodes locationCodes;
    private final TransactionTemplate transactionTemplate;
    private final Resource seedFile;

    public LocationSeeder(StateRepository stateRepository, CityRepository cityRepository,
                          LocationCodes locationCodes, TransactionTemplate transactionTemplate,
                          @Value("${app.locations.seed-file:classpath:seed/locations.yml}") Resource seedFile) {
        this.stateRepository = stateRepository;
        this.cityRepository = cityRepository;
        this.locationCodes = locationCodes;
        this.transactionTemplate = transactionTemplate;
        this.seedFile = seedFile;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        List<SeedState> seed = seedFile.exists() ? read() : List.of();
        if (stateRepository.count() == 0) {
            if (seed.isEmpty()) {
                log.warn("No states in the database and seed file {} not found or empty.", seedFile);
                return;
            }
            try {
                int cities = transactionTemplate.execute(status -> save(seed));
                log.info("Seeded {} states and {} cities from {}", seed.size(), cities, seedFile);
            } catch (DataIntegrityViolationException e) {
                log.info("States were seeded by another instance; skipping.");
            }
        }
        try {
            int assigned = transactionTemplate.execute(status -> assignMissingCodes(seed));
            if (assigned > 0) {
                log.info("Assigned application number codes to {} states and cities", assigned);
            }
        } catch (DataIntegrityViolationException e) {
            log.info("Location codes were assigned by another instance; skipping.");
        }
    }

    private List<SeedState> read() throws IOException {
        var sources = new YamlPropertySourceLoader().load(seedFile.getDescription(), seedFile);
        List<SeedState> seed = new Binder(ConfigurationPropertySources.from(sources))
                .bind("locations", Bindable.listOf(SeedState.class))
                .orElseThrow(() -> new IllegalStateException("No 'locations' list in " + seedFile));
        Set<String> codes = new HashSet<>();
        for (SeedState entry : seed) {
            String code = seedCode(entry);
            if (code != null && (!code.matches("[A-Z]{2}") || !codes.add(code))) {
                throw new IllegalStateException("State code '" + entry.code() + "' of " + entry.state() + " in "
                        + seedFile + " must be two letters and unique");
            }
        }
        return seed;
    }

    private static String seedCode(SeedState entry) {
        return entry.code() == null || entry.code().isBlank() ? null
                : entry.code().strip().toUpperCase(Locale.ROOT);
    }

    private int save(List<SeedState> seed) {
        Set<String> stateCodes = new HashSet<>();
        seed.stream().map(LocationSeeder::seedCode).filter(c -> c != null).forEach(stateCodes::add);
        int count = 0;
        for (SeedState entry : seed) {
            String code = seedCode(entry);
            if (code == null) {
                code = LocationCodes.derive(entry.state(), stateCodes);
                stateCodes.add(code);
            }
            State state = stateRepository.save(new State(entry.state().strip(), code));
            Set<String> names = new LinkedHashSet<>();
            for (String city : entry.cities() == null ? List.<String>of() : entry.cities()) {
                if (city != null && !city.isBlank()) {
                    names.add(city.strip());
                }
            }
            Set<String> cityCodes = new HashSet<>();
            for (String name : names) {
                String cityCode = LocationCodes.derive(name, cityCodes);
                cityCodes.add(cityCode);
                cityRepository.save(new City(name, cityCode, state));
            }
            count += names.size();
        }
        stateRepository.flush();
        return count;
    }

    private int assignMissingCodes(List<SeedState> seed) {
        Map<String, String> seedCodes = new HashMap<>();
        seed.forEach(entry -> seedCodes.put(entry.state().strip(), seedCode(entry)));
        int count = 0;
        for (State state : stateRepository.findByCodeIsNullOrderByIdAsc()) {
            String preferred = seedCodes.get(state.getName());
            if (preferred != null && !stateRepository.findAllCodes().contains(preferred)) {
                state.setCode(preferred);
                stateRepository.saveAndFlush(state);
            } else {
                locationCodes.codeOf(state);
            }
            count++;
        }
        for (City city : cityRepository.findByCodeIsNullOrderByIdAsc()) {
            locationCodes.codeOf(city);
            count++;
        }
        return count;
    }
}
