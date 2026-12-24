---
number: 26
title: "Architecture rules checked with ArchUnit"
status: Accepted
date: 2026-12-24
---

## Context

Several conventions of the library lived only in the ADRs and in code review: nullness
annotations, the shape of the sealed types, the registration of adapters, how fatal
throwables are handled at the integration borders. Nothing failed the build when a new
type forgot one of them. Release 0.3.1 was largely about fixing one such convention
after the fact.

JPMS already enforces the dependencies between modules
([ADR-002](https://domix.github.io/dmx-fun/adr/adr-002-jpms/)), and almost every module
has a single package, so there are no layers to protect. What is missing is a check for
conventions.

## Decision

Check the conventions with [ArchUnit](https://www.archunit.org/) tests that run in the
main build.

**One project for every module.** The rules live in `:core:architecture`, a test-only
project that is not published. It reads the compiled classes of every module in the
registry of the root `build.gradle`, so registering a module is enough to cover it.
Rules are never copied into a module.

**Rules for every module** (`ArchitectureTest`):

| Rule | Exceptions |
|---|---|
| Public top-level types are `@NullMarked` ([ADR-008](https://domix.github.io/dmx-fun/adr/adr-008-jspecify-null-safety/)) | Annotations |
| Public interfaces are sealed or `@FunctionalInterface` | Annotations |
| Variants of a sealed interface are records ([ADR-003](https://domix.github.io/dmx-fun/adr/adr-003-sealed-interfaces-records/)) | None |
| Public classes are final | Spring and Quarkus classes, which the frameworks subclass; JAXB element holders; both `DmxFunModule` |
| Public types are in a package that their own module exports | None |
| Helper types, such as `Containers` and `Unchecked`, are not public | None |
| A method that catches `Throwable` or `Exception`, or calls `Try.of` or `Try.run`, goes through `NonFatal` | The core, where `Try` captures everything by design; `DmxTransactionalAspect.proceed`, which rethrows |
| Fields of public classes are final (core only) | Three memoized values, in `Lazy`, `NonEmptyMap` and `NonEmptySet` |

**Rules for a family of classes** (`IntegrationFamiliesTest`):

| Family | Rule |
|---|---|
| JSON-B, JAXB and Jackson | Every adapter, serializer and deserializer is registered |
| Jackson 2 and 3 | Both modules support the same types ([ADR-024](https://domix.github.io/dmx-fun/adr/adr-024-parallel-peer-major-lines/)) |
| `Dmx*` wrappers | They are created with `of(...)`, and a method that runs a `CheckedSupplier` is named after what it returns |
| Spring Boot | Every auto-configuration is in the `.imports` file, and every bean has a documented `dmx.fun.*.enabled` property |

`ModuleTest`, in `:core:lib`, checks that the core requires only `java.base` and JSpecify.

**Violations are fixed or named.** An exception is written in the rule, with its reason.
`FreezingArchRule`, which records the existing violations and accepts them, is not used:
it hides them.

## Consequences

**Positive:**
- A forgotten convention fails the build and names the class. Before, it depended on
  whoever reviewed the change.
- The exceptions are explicit and have a reason next to them.
- The rule about `NonFatal` found a real defect on its first run: `fun-observation` and
  `fun-tracing` returned fatal throwables as an ordinary `Failure`.

**Negative / tradeoffs:**
- The rules only run in the main build. The tests of a single module do not include them.
- ArchUnit does not see what is inside a `catch` block, so the `NonFatal` rule works per
  method: one with two `catch` blocks passes if only one of them complies. Captures that
  are not a `catch`, such as Reactor's error operators, are out of its reach.
- `fun-quarkus-deployment` is not covered, because it is not in the module registry.

## Alternatives considered

- **Code review only:** it is how the conventions were enforced before, and it missed
  several of them.
- **Rules inside each module:** they would be copied into every module and would drift
  apart.
- **A shared library of rules that each module applies:** it needs the same test class and
  dependency in every module, and a new module that forgets them is not checked.
- **Checkstyle or Error Prone:** they check one source file at a time. Most of these rules
  relate several classes, or classes and resources.
