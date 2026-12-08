package za.ac.richfield.tmh.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import za.ac.richfield.tmh.dto.FuelCreateRequest;
import za.ac.richfield.tmh.model.FuelRecord;
import za.ac.richfield.tmh.security.CustomUserDetails;
import za.ac.richfield.tmh.service.FuelService;

import java.util.List;

@RestController
@RequestMapping("/api/fuel")
public class FuelController {
    private final FuelService fuelService;

    public FuelController(FuelService fuelService) {
        this.fuelService = fuelService;
    }

    @GetMapping
    public List<FuelRecord> list(@AuthenticationPrincipal CustomUserDetails user) {
        return fuelService.listFuelRecords(user);
    }

    @PostMapping
    public FuelRecord create(@Valid @RequestBody FuelCreateRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return fuelService.recordFuel(req, user);
    }
}
