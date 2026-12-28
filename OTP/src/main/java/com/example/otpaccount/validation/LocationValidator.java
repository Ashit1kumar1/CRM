package com.example.otpaccount.validation;

import com.example.otpaccount.dto.RegistrationRequest;
import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.StateRepository;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class LocationValidator implements ConstraintValidator<ValidLocation, RegistrationRequest> {

    private final StateRepository stateRepository;
    private final CityRepository cityRepository;

    public LocationValidator(StateRepository stateRepository, CityRepository cityRepository) {
        this.stateRepository = stateRepository;
        this.cityRepository = cityRepository;
    }

    @Override
    public boolean isValid(RegistrationRequest request, ConstraintValidatorContext context) {
        // Missing ids are reported by @NotNull on the fields.
        if (request == null || request.stateId() == null || request.cityId() == null
                || cityRepository.findByIdAndStateId(request.cityId(), request.stateId()).isPresent()) {
            return true;
        }
        if (!stateRepository.existsById(request.stateId())) {
            return fail(context, "stateId", "State is not valid");
        }
        return fail(context, "cityId", "City is not in the selected state");
    }

    private static boolean fail(ConstraintValidatorContext context, String field, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
        return false;
    }
}
