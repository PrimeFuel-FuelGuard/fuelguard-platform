# References: provider/ProviderRecommendationTest.java
#             fleet/FleetControllerTest.java
@fleet
Feature: Fleet resource eligibility and recommendation
  @US-22 @US-49
  Scenario: Recommend the smallest sufficient available tanker without assigning it
    Given an accepted request linked to an order owned by the provider
    And two sufficient unreserved tankers of different capacities
    And an eligible driver
    When the provider requests a delivery recommendation
    Then the recommendation should select the smaller sufficient tanker
    And no delivery should be created for the order

  @US-45 @TS-18
  Scenario: Deactivate and reactivate a driver
    Given an existing driver owned by the authenticated provider
    When the provider deactivates the driver
    Then the response status should be 200
    And the driver should be inactive
    When the provider reactivates the driver
    Then the response status should be 200
    And the driver should be active

  @US-44 @TS-19
  Scenario: Deactivate and reactivate a tanker
    Given an existing tanker owned by the authenticated provider
    When the provider deactivates the tanker
    Then the response status should be 200
    And the tanker should be inactive
    When the provider reactivates the tanker
    Then the response status should be 200
    And the tanker should be active
