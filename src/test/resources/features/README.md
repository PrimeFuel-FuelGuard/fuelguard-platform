# Gherkin acceptance scenarios

These eight feature files specify existing FuelGuard business behavior and
trace scenarios to the User Stories and Technical Stories from the course
Product Backlog. Tags identify the related story, not proof that the whole
story is covered. The comments identify the existing Java tests under
`src/test/java/com/primefuel/fuelguard/platform/` used as reference.

The scenarios include HTTP contract checks where the reference tests use
MockMvc and service-level behavior where the tests exercise application
services. They do not constitute a new executable Cucumber suite: no step
definitions, runner or production changes are included. The corresponding
JUnit/Spring tests are executable independently using the existing Maven
test configuration. No execution result is asserted by this commit.

For Sprint 4, the fleet registry, payment, notification and inventory
scenarios are directly related to the backlog scope; telemetry,
replenishment, ordering and delivery scenarios describe regression scope
from earlier increments. The files do not claim coverage of PDF export,
mobile UI, internationalization or actual physical devices.
