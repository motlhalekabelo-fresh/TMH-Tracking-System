package za.ac.richfield.tmh.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import za.ac.richfield.tmh.dto.DriverCreateRequest;
import za.ac.richfield.tmh.model.Driver;
import za.ac.richfield.tmh.security.CustomUserDetails;
import za.ac.richfield.tmh.service.DriverService;

import java.util.List;

@RestController
@RequestMapping("/api/drivers")
public class DriverController {
    private final DriverService driverService;

    public DriverController(DriverService driverService) {
        this.driverService = driverService;
    }

    @GetMapping
    public List<Driver> list(@AuthenticationPrincipal CustomUserDetails user) {
        return driverService.listDrivers(user);
    }

    @PostMapping
    public Driver create(@Valid @RequestBody DriverCreateRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return driverService.createDriver(req, user);
    }

    @PostMapping("/{driverId}/deactivate")
    public Driver deactivate(@PathVariable int driverId, @AuthenticationPrincipal CustomUserDetails user) {
        return driverService.deactivateDriver(driverId, user);
    }

    @PostMapping("/{driverId}/activate")
    public Driver activate(@PathVariable int driverId, @AuthenticationPrincipal CustomUserDetails user) {
        return driverService.activateDriver(driverId, user);
    }
}
