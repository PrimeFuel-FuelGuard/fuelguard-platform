# Reference: replenishment/RefillGenerationIntegrationTest.java
@US-50 @TS-15 @replenishment
Feature: Automatic replenishment generation
  Scenario: Repeated low readings create a single request
    Given a tank with capacity 500 litres and a configured automatic refill policy
    And its measured level is 50 litres
    When 100 distinct validated low-level readings are evaluated
    Then exactly one replenishment request should exist for that tank
    And the request source should be AUTOMATIC

  Scenario: Disabled automation does not generate requests
    Given a tank with automatic replenishment disabled
    And its measured level is 50 litres
    When 100 distinct low-level readings are evaluated
    Then no replenishment request should be generated
    And one refill episode should be recorded

  Scenario: A replay does not duplicate an episode
    Given a tank with an active automatic refill policy and a low level
    When the same validated reading identity is evaluated twice
    Then exactly one replenishment request should exist
    And exactly one refill episode should exist
