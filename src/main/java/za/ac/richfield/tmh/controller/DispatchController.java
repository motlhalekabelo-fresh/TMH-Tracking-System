package za.ac.richfield.tmh.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import za.ac.richfield.tmh.dto.DispatchCreateRequest;
import za.ac.richfield.tmh.model.DispatchRequest;
import za.ac.richfield.tmh.security.CustomUserDetails;
import za.ac.richfield.tmh.service.DispatchService;

import java.util.List;

@RestController
@RequestMapping("/api/dispatches")
public class DispatchController {
    private final DispatchService dispatchService;

    public DispatchController(DispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @GetMapping
    public List<DispatchRequest> list(@AuthenticationPrincipal CustomUserDetails user) {
        return dispatchService.listDispatches(user);
    }

    @PostMapping
    public DispatchRequest create(@Valid @RequestBody DispatchCreateRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return dispatchService.createDispatch(req, user);
    }

    @PutMapping("/{id}")
    public DispatchRequest update(@PathVariable int id, @Valid @RequestBody DispatchCreateRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return dispatchService.updateDispatch(id, req, user);
    }

    @PostMapping("/{id}/cancel")
    public DispatchRequest cancel(@PathVariable int id, @AuthenticationPrincipal CustomUserDetails user) {
        return dispatchService.cancelDispatch(id, user);
    }
}
