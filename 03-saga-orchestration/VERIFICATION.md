# Delivery verification
- Java 21 syntax parsing passed for all 29 Java source files; four POMs validated as XML and no cross-service Java imports.
- Maven 3.9.11 initially could not resolve dependencies (DNS). A temporary execution-environment proxy/truststore allowed dependency resolution. Standard package build then reached compilation but the stripped environment JDK lacked --release 21 support. Actual three-module Maven compilation passed with command-line overrides `mvn -o -DskipTests -Dmaven.compiler.release= -Dmaven.compiler.source=21 -Dmaven.compiler.target=21 compile`. The delivered POM keeps standard Java 21 settings; the workaround is not needed on a full JDK. Runnable JAR packaging was not completed.
- Actual compiled services started on alternate localhost ports against isolated temporary H2 databases (MySQL compatibility mode). First smoke attempt timed out during slow startup; with a longer startup allowance, the following REST checks passed. This was a live smoke test, not JUnit.
- MySQL 8.0.46 migration, recovery of the user's existing V2 order, actual Eclipse import, and MySQL-specific concurrent locking behavior remain unverified. H2 is not MySQL. Manual practical test plan is in README.
- Existing V1 and V2 source and remote GitHub repository were not modified. ZIP contains new source only.

## REST smoke results

- Three services healthy; seeded stock 12
- Successful order
- Automatic compensation restores stock
- Repeated recovery leaves stock unchanged
- Repeated recovery leaves stock unchanged
- Repeated Inventory release is idempotent
- Repeated Inventory release is idempotent
- Confirmed order compensation refused
- Compensation failure leaves reservation
- Recovery restores stock exactly once
- Unknown payment does not release stock
- Unknown outcome recovery does not release stock
