package com.example.otpaccount.service;

import com.example.otpaccount.domain.City;
import com.example.otpaccount.domain.State;
import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.StateRepository;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Two-letter state and city codes used in application numbers. A state or city without a code (e.g. one added
 * with SQL) gets one the first time it is needed: city codes are unique within their state, state codes overall.
 */
@Component
public class LocationCodes {

    private final StateRepository stateRepository;
    private final CityRepository cityRepository;

    public LocationCodes(StateRepository stateRepository, CityRepository cityRepository) {
        this.stateRepository = stateRepository;
        this.cityRepository = cityRepository;
    }

    /** Returns the state's code, assigning and saving one first if needed. Call inside a transaction. */
    public String codeOf(State state) {
        if (state.getCode() == null) {
            state.setCode(derive(state.getName(), stateRepository.findAllCodes()));
            stateRepository.saveAndFlush(state);
        }
        return state.getCode();
    }

    /** Returns the city's code, assigning and saving one first if needed. Call inside a transaction. */
    public String codeOf(City city) {
        if (city.getCode() == null) {
            city.setCode(derive(city.getName(), cityRepository.findCodesByStateId(city.getState().getId())));
            cityRepository.saveAndFlush(city);
        }
        return city.getCode();
    }

    /**
     * Picks the first unused code from: the initials of the first two words (Navi Mumbai -> NM), the first two
     * letters (Pune -> PU), the first letter with each later letter (Nashik -> NS when NA is taken), then any.
     */
    static String derive(String name, Set<String> used) {
        String ascii = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT);
        String[] words = Arrays.stream(ascii.split("[^A-Z]+")).filter(w -> !w.isEmpty()).toArray(String[]::new);
        String letters = String.join("", words);

        Set<String> candidates = new LinkedHashSet<>();
        if (words.length > 1) {
            candidates.add("" + words[0].charAt(0) + words[1].charAt(0));
        }
        for (int i = 1; i < letters.length(); i++) {
            candidates.add("" + letters.charAt(0) + letters.charAt(i));
        }
        char first = letters.isEmpty() ? 'X' : letters.charAt(0);
        for (char c = 'A'; c <= 'Z'; c++) {
            candidates.add("" + first + c);
        }
        for (char a = 'A'; a <= 'Z'; a++) {
            for (char b = 'A'; b <= 'Z'; b++) {
                candidates.add("" + a + b);
            }
        }
        return candidates.stream().filter(code -> !used.contains(code)).findFirst()
                .orElseThrow(() -> new IllegalStateException("No two-letter code left for " + name));
    }
}
