package com.primefuel.fuelguard.platform.equipment.interfaces.rest.resources;

public record DeviceCredentialResource(
        Long tankId,
        String deviceId,
        String channel,
        Long credentialId,
        Integer tokenVersion,
        String token) {

    @Override
    public String toString() {
        return "DeviceCredentialResource[tankId=" + tankId + ", deviceId=" + deviceId
                + ", channel=" + channel + ", credentialId=" + credentialId
                + ", tokenVersion=" + tokenVersion + "]";
    }
}
