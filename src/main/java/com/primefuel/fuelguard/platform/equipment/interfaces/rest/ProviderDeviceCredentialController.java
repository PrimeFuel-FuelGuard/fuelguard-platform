package com.primefuel.fuelguard.platform.equipment.interfaces.rest;

import com.primefuel.fuelguard.platform.equipment.api.ProviderBuyerAccess;
import com.primefuel.fuelguard.platform.equipment.devicebinding.application.internal.commandservices.DeviceCredentialServiceImpl;
import com.primefuel.fuelguard.platform.equipment.devicebinding.domain.model.aggregates.DeviceBinding;
import com.primefuel.fuelguard.platform.equipment.devicebinding.domain.model.commands.ProvisionDeviceCredentialCommand;
import com.primefuel.fuelguard.platform.equipment.devicebinding.domain.model.commands.RotateDeviceCredentialCommand;
import com.primefuel.fuelguard.platform.equipment.devicebinding.domain.model.commands.RevokeDeviceCredentialCommand;
import com.primefuel.fuelguard.platform.equipment.devicebinding.domain.repositories.DeviceBindingRepository;
import com.primefuel.fuelguard.platform.equipment.interfaces.rest.resources.DeviceCredentialResource;
import com.primefuel.fuelguard.platform.iam.api.TenantAccess;
import com.primefuel.fuelguard.platform.shared.interfaces.rest.transform.ResponseEntityAssembler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(value = "/api/provider/tanks/{tankId}/device-credential", produces = "application/json")
@PreAuthorize("@currentUserAccess.isProvider()")
@Tag(name = "Tanques del distribuidor")
public class ProviderDeviceCredentialController {
    private final DeviceCredentialServiceImpl credentials;
    private final DeviceBindingRepository bindings;
    private final ProviderBuyerAccess buyers;
    private final TenantAccess access;

    public ProviderDeviceCredentialController(DeviceCredentialServiceImpl credentials,
                                              DeviceBindingRepository bindings,
                                              ProviderBuyerAccess buyers,
                                              TenantAccess access) {
        this.credentials = credentials;
        this.bindings = bindings;
        this.buyers = buyers;
        this.access = access;
    }

    @PostMapping
    @Operation(summary = "Emitir credencial del dispositivo")
    public ResponseEntity<?> issue(@PathVariable @Positive Long tankId,
                                   @RequestParam(required = false) String channel) {
        var binding = openBinding(tankId, channel);
        var result = credentials.handle(new ProvisionDeviceCredentialCommand(
                binding.getDeviceId(), binding.getChannel()));
        return ResponseEntityAssembler.toResponseEntityFromResult(result,
                issued -> new DeviceCredentialResource(tankId, issued.deviceId(), issued.channel(),
                        issued.credentialId(), issued.tokenVersion(), issued.rawToken()),
                HttpStatus.CREATED);
    }

    @PostMapping("/rotate")
    @Operation(summary = "Rotar credencial del dispositivo")
    public ResponseEntity<?> rotate(@PathVariable @Positive Long tankId,
                                    @RequestParam(required = false) String channel) {
        var binding = openBinding(tankId, channel);
        var result = credentials.handle(new RotateDeviceCredentialCommand(
                binding.getDeviceId(), binding.getChannel()));
        return ResponseEntityAssembler.toResponseEntityFromResult(result,
                issued -> new DeviceCredentialResource(tankId, issued.deviceId(), issued.channel(),
                        issued.credentialId(), issued.tokenVersion(), issued.rawToken()),
                HttpStatus.OK);
    }

    @PostMapping("/revoke")
    @Operation(summary = "Revocar credencial del dispositivo")
    public ResponseEntity<?> revoke(@PathVariable @Positive Long tankId,
                                    @RequestParam(required = false) String channel) {
        var binding = openBinding(tankId, channel);
        var result = credentials.handle(new RevokeDeviceCredentialCommand(
                binding.getDeviceId(), binding.getChannel()));
        return ResponseEntityAssembler.toResponseEntityFromResult(result,
                id -> new DeviceCredentialResource(tankId, binding.getDeviceId(), binding.getChannel(),
                        id, null, null), HttpStatus.OK);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> handleBindingError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).build();
    }

    private DeviceBinding openBinding(Long tankId, String channel) {
        var provider = access.currentProviderId()
                .orElseThrow(() -> new AccessDeniedException("Provider identity or ownership required"));
        if (!buyers.canReadTank(provider, tankId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        var candidates = bindings.findOpenByTankId(tankId).stream()
                .filter(binding -> channel == null || channel.equals(binding.getChannel()))
                .toList();
        if (candidates.size() > 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Channel is required");
        }
        if (candidates.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return candidates.get(0);
    }
}
