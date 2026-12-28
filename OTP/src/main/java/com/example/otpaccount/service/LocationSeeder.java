package com.example.otpaccount.service;

import com.example.otpaccount.domain.City;
import com.example.otpaccount.domain.State;
import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.StateRepository;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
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
 */
@Component
public class LocationSeeder implements ApplicationRunner {

    private static final Logger log = LogManager.getLogger(LocationSeeder.class);

    record SeedState(String state, List<String> cities) {
    }

    private final StateRepository stateRepository;
    private final CityRepository cityRepository;
    private final TransactionTemplate transactionTemplate;
    private final Resource seedFile;

    public LocationSeeder(StateRepository stateRepository, CityRepository cityRepository,
                          TransactionTemplate transactionTemplate,
                          @Value("${app.locations.seed-file:classpath:seed/locations.yml}") Resource seedFile) {
        this.stateRepository = stateRepository;
        this.cityRepository = cityRepository;
        this.transactionTemplate = transactionTemplate;
        this.seedFile = seedFile;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (stateRepository.count() > 0) {
            return;
        }
        if (!seedFile.exists()) {
            log.warn("No states in the database and seed file {} not found; State and City are hidden.", seedFile);
            return;
        }
        List<SeedState> seed = read();
        try {
            int cities = transactionTemplate.execute(status -> save(seed));
            log.info("Seeded {} states and {} cities from {}", seed.size(), cities, seedFile);
        } catch (DataIntegrityViolationException e) {
            log.info("States were seeded by another instance; skipping.");
        }
    }

    private List<SeedState> read() throws IOException {
        var sources = new YamlPropertySourceLoader().load(seedFile.getDescription(), seedFile);
        return new Binder(ConfigurationPropertySources.from(sources))
                .bind("locations", Bindable.listOf(SeedState.class))
                .orElseThrow(() -> new IllegalStateException("No 'locations' list in " + seedFile));
    }

    private int save(List<SeedState> seed) {
        int count = 0;
        for (SeedState entry : seed) {
            State state = stateRepository.save(new State(entry.state().strip()));
            Set<String> names = new LinkedHashSet<>();
            for (String city : entry.cities() == null ? List.<String>of() : entry.cities()) {
                if (city != null && !city.isBlank()) {
                    names.add(city.strip());
                }
            }
            cityRepository.saveAll(names.stream().map(name -> new City(name, state)).toList());
            count += names.size();
        }
        stateRepository.flush();
        return count;
    }
}
