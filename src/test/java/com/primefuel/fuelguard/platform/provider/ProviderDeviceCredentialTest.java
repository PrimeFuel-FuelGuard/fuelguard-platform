package com.primefuel.fuelguard.platform.provider;

import com.primefuel.fuelguard.platform.equipment.api.DeviceAuthentication;
import com.primefuel.fuelguard.platform.equipment.devicebinding.domain.model.aggregates.DeviceBinding;
import com.primefuel.fuelguard.platform.equipment.devicebinding.domain.repositories.DeviceBindingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProviderDeviceCredentialTest extends ProviderReadTestSupport {
    private static final String PATH = "/api/provider/tanks/{id}/device-credential";

    @Autowired DeviceBindingRepository bindings;
    @Autowired DeviceAuthentication authentication;
    @Autowired ObjectMapper mapper;

    @Test
    void issuesRotatesAndRevokesCredential() throws Exception {
        var f = fixture(true, false);
        var device = "credential-test-" + f.tank();
        bindings.save(new DeviceBinding(f.org(), device, "level", f.tank(),
                Instant.now().minusSeconds(60)));

        mvc.perform(post(PATH, f.tank()).with(provider(f.provider() + 50000)))
                .andExpect(status().isNotFound());

        var issued = mvc.perform(post(PATH, f.tank()).param("channel", "level")
                        .with(provider(f.provider())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deviceId").value(device))
                .andExpect(jsonPath("$.tokenVersion").value(1))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        var first = mapper.readTree(issued.getResponse().getContentAsString()).get("token").asText();
        assertThat(authentication.authenticate(device, "level", first, Instant.now()).authenticated()).isTrue();

        mvc.perform(post(PATH, f.tank()).with(provider(f.provider())))
                .andExpect(status().isConflict());

        var rotated = mvc.perform(post(PATH + "/rotate", f.tank()).with(provider(f.provider())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenVersion").value(2))
                .andReturn();
        var second = mapper.readTree(rotated.getResponse().getContentAsString()).get("token").asText();
        assertThat(second).isNotEqualTo(first);
        assertThat(authentication.authenticate(device, "level", first, Instant.now()).authenticated()).isFalse();
        assertThat(authentication.authenticate(device, "level", second, Instant.now()).authenticated()).isTrue();

        mvc.perform(post(PATH + "/revoke", f.tank()).with(provider(f.provider())))
                .andExpect(status().isOk());
        assertThat(authentication.authenticate(device, "level", second, Instant.now()).authenticated()).isFalse();
    }
}
