# Reference: telemetry/TelemetryIngestTest.java
# These scenarios describe existing JUnit assertions; no Cucumber runner is configured.
@US-51 @telemetry
Feature: Validated telemetry ingestion
  Scenario: Store an authenticated reading only once
    Given a provisioned device bound to a tank
    When it submits a valid reading of 250 litres
    And it repeats the same device, channel and sequence with a different level
    Then only one reading should be stored
    And the stored level should remain 250 litres
    And only one validated reading event should be published

  Scenario: Quarantine an unknown device credential
    Given a device with an active tank binding
    When a reading is received with a forged credential
    Then the reading should be quarantined with reason UNKNOWN_CREDENTIAL
    And no validated reading event should be published

  Scenario: Reject a negative level
    Given a provisioned device bound to a tank
    When it submits a reading with a level of -5 gallons
    Then ingestion should fail
    And no reading should be stored
