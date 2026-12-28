# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.4.0] - 2026-12-24

Even coverage: the types that the core has are now supported where the integrations had left them
out. `Either` works in Spring MVC, WebFlux and Reactor, `Validated` in Quarkus transactions,
`NonEmptySet` and `NonEmptyMap` in JSON-B and JAXB, and `Lazy` in the AssertJ assertions.
Operations that the main types have in common now have the same names. One change is breaking,
and three change behaviour: see #615, #616, #619 and #696 below.

### ⚠ Breaking changes

- **`HttpError` has a new case, `DeserializationFailure`** (#615) in `fun-http`. When the deserializer
  passed to `DmxHttpClient.send` throws or returns `null`, the error is now `DeserializationFailure`
  instead of `NetworkFailure`, so a retry on network failures no longer repeats a request whose body
  cannot be read. Migration: add the case to every exhaustive `switch` over `HttpError`, and check
  code that expects `NetworkFailure` for these errors. A fatal failure in the deserializer, such as
  an `InterruptedException`, is now rethrown.

### Added

- **Names for `Guard`** (#507). `named("username")` gives a guard a name for logs and metrics, `name()`
  returns it, and `isNamed()` tells whether there is one. `withMessage`, `mapMessages`, `negate`,
  `contramap` and `narrow` keep the name; a composition such as `and` or `allOf` starts without one.
  `checkToTry` and the `GuardAssert` failure messages include the name. A class that implements `Guard`
  and already has a `String name()` method now overrides this one.
- **`LazyAssert` in `fun-assertj`** (#621). `isEvaluated` and `isNotEvaluated` check a `Lazy` without
  evaluating it; `hasValue`, `hasValueSatisfying` and `failsWith` evaluate it if needed.
- **JSON-B and JAXB adapters for `NonEmptySet` and `NonEmptyMap`** (#620) in `fun-jakarta-jaxb`.
  In JSON, a set is an array and a map an object, as in the Jackson modules. In XML, a set has
  `<item>` children and a map `<entry>` children. The head goes first, and empty input or a `null`
  inside it fails.
- **`TxValidated` and `@TransactionalValidated` in `fun-quarkus`** (#619). The transaction commits on
  `Valid` and rolls back on `Invalid` or an exception, as in `fun-spring`. A method that returns
  `Validated` in a class annotated with `@TransactionalResult` or `@TransactionalTry` now also rolls
  back on `Invalid`; before, it committed.
- **The same combinator names across `Option`, `Result`, `Try` and `Validated`** (#625).
  `Result` and `Try` have `zipWith`, `map2` and `map3`. `Try` has `peek` and `peekError`, which do
  the same as `onSuccess` and `onFailure`. `Validated` has `recover`, `recoverWith` and `orElse`.
- **Spring MVC controllers can return `Either`** (#616). With `fun-spring-boot`, a `Right` responds
  200 and a `Left` responds 422, each with the unwrapped value as the body.
  `dmx.fun.mvc.either-handler.left-status` sets another status for `Left`. Before, an application
  with the Jackson module responded 200 with `{"right": ...}` or `{"left": ...}`;
  `dmx.fun.mvc.either-handler.enabled=false` keeps that.
- **`WebfluxFun.fromEither` and `WebfluxEntity.fromEither`** (#617) map an `Either` with the same
  convention as Spring MVC: `Right` responds 200, `Left` responds 422, and an empty `Mono` responds
  404. Overloads take a mapper for the `Left`, and in `WebfluxFun` also one for the `Right`.
- **`Either` conversions in `ReactorFun`** (#618). `toMono(either, leftMapper)` turns a `Left` into
  an error signal, and `toMonoEither` turns an error signal or an empty `Mono` into a `Left`.
  `toEither` is the blocking variant.
- **`Lazy`: `zip`, `zipWith` and `sequence`** (#624) combine independent lazy values into one.
  Nothing is evaluated until the result is, and evaluation stops at the first supplier that throws.
- **`NonEmptyList`: `flatMap`, `filter` and `sequenceOption`** (#622). `flatMap` concatenates the
  mapped lists and never gives an empty one. `filter` returns an `Option`, as in `NonEmptySet`.
  `sequenceOption` is the name `NonEmptySet` and `NonEmptyMap` already use; `sequence` stays as an
  alias.
- **`Either`: `sequence`, `traverse`, `zip` and conversions in** (#623). `Either.sequence` and
  `Either.traverse` turn an `Iterable` or a `Stream` into an `Either<L, List<R>>`, stopping at the
  first `Left`. `zip` combines two right values into a `Tuple2`. `fromOptional`, `fromOption`,
  `fromResult` and `fromTry` build an `Either` from the other types; the first two take a
  `Supplier`, so the left value is computed only when it is needed.
- **`NonFatal.restoreInterruptIfPresent(Throwable)`** (#651) sets the current thread's interrupt
  flag when the throwable, or one in its cause chain, is an `InterruptedException`. It is for code
  that wraps a checked exception in an unchecked one, and it never rethrows. `Lazy` and
  `fun-resilience4j` now use it instead of their own copies; they behave as before.

### Changed

- **Supported Spring lines are now those that support Java 25** (#657), the version dmx-fun
  requires: Spring Framework 6.2, 7.0 and 7.1, and Spring Boot 3.5, 4.0, 4.1 and 4.2. Spring
  Framework 6.0 and 6.1 and Spring Boot 3.3 and 3.4 are no longer tested or supported. Spring
  Framework 7.1 and Spring Boot 4.0 and 4.2 are new in the compatibility matrices, and each Spring
  Boot version is now tested with the Spring Framework version it manages.

### Fixed

- **`fun-observation`, `fun-tracing`: fatal throwables are rethrown, not captured** (#696), as #614
  did in `fun-micrometer`. `DmxObservation`, `DmxObserved`, `DmxTracing` and `DmxTraced` used to
  return an `OutOfMemoryError` or an `InterruptedException` as a `Failure`, and an interruption also
  lost the thread's interrupt flag. The failure is still recorded first. Code that inspected a
  `Failure` for these throwables will now see them propagate.
- **JSON-B adapters registered with `DmxFunJsonbAdapters.all()` are applied** (#687) to values
  written on their own, in a list or inside another dmx-fun value. Yasson ignored them: an `Option`
  was written with its internal properties, and a `Result` failed. The adapters now implement
  `JsonbAdapter` for the raw types, such as `Option` instead of `Option<?>`. A field such as
  `Option<String>` still needs `@JsonbTypeAdapter`, as the guide now explains.
- **`Lazy.get()` restores the interrupt flag on every call** (#624). A `Lazy` built from one that
  failed with an `InterruptedException`, for example with `map`, `flatMap` or `fromFuture`, set the
  flag only on the first call. It is now also set when the supplier throws a `RuntimeException`
  caused by an `InterruptedException`.
- **`fun-spring`, `fun-quarkus`: the transaction interceptors no longer hide an interruption**
  (#651). When a method annotated with `@TransactionalResult`, `@TransactionalTry` or, in Spring,
  `@TransactionalValidated` throws an `InterruptedException`, or a checked exception caused by
  one, the thread's interrupt flag is now set when the call returns. It is set after the rollback,
  so the rollback does not run on an interrupted thread. The exception thrown does not change: a
  `RuntimeException` that wraps the original.
- **`fun-spring-boot`: the auto-configurations load on the module path** (#664). In a modular
  application, the transactional aspect, Spring MVC and WebFlux auto-configurations failed at
  startup with an `InaccessibleObjectException`, because the module did not open their packages to
  Spring. The `--add-opens dmx.fun.spring.boot/...=spring.core` arguments are no longer needed.
  Nothing changes on the classpath.

## [0.3.1] - 2026-12-15

A maintenance release about fatal errors and interruptions at the integration borders. The
adapters that capture a failure as a `Try` now let the JVM's fatal conditions through, an
interrupted call is no longer retried, and the thread's interrupt flag survives every wrap. Two
of these are behaviour changes; read "Changed" before upgrading.

### Changed

- **`fun-resilience4j`, `fun-micrometer`: fatal throwables are rethrown, not captured** (#614,
  #633). `executeTry` / `executeResult` on `DmxRetry`, `DmxCircuitBreaker`, `DmxBulkhead` and
  `DmxRateLimiter`, and `DmxMicrometer.recordTry` / `recordResult`, used to return a fatal
  throwable as a `Failure`. They now go through `NonFatal.rethrowIfFatal`: a
  `VirtualMachineError` or `LinkageError` propagates as is, and an `InterruptedException`
  surfaces as a `CompletionException` (the original failure is its cause) with the interrupt
  flag restored. `recordTry` records the `failure` outcome, the duration and the exception
  counter before rethrowing; if the exception classifier itself throws, the counter is skipped
  and the fatal throwable still propagates. Code that inspected a `Failure` for these throwables
  will now see them propagate.
- **`DmxRetry` stops retrying when a call is interrupted** (#650, #653). Resilience4J treats an
  `InterruptedException` as a failed attempt, so the supplier ran again and the policy slept
  between attempts. An interruption thrown by the supplier, directly, through its cause chain or
  as a suppressed exception, now ends the retry on that attempt. The policy publishes no retry
  or error event for it.
- **Resilience4J 2.0.x is no longer supported; 2.1.0 is the minimum** (#653). When a thread is
  interrupted while a retry policy waits between attempts, 2.0.x reports a
  `NullPointerException` and clears the interrupt flag. The compatibility matrix now covers
  2.1.0 to 2.4.0.

### Added

- **`fun-jakarta-jaxb`: `NonEmptyListXmlAdapter`** (#578, #648). A `NonEmptyList` field marshals
  to one repeated `<item>` child per element, head first. It is registered in
  `DmxFunXmlAdapters.all()`, which now returns five adapters. An element without `<item>`
  children is rejected; with the default `Unmarshaller` that leaves the field `null`, and a
  `ValidationEventHandler` that returns `false` turns it into an `UnmarshalException`.

### Fixed

- **Interrupt flag on unwrap** (#539, #633). `Lazy.get()` and the `executeResultTyped` methods of
  the Resilience4J adapters restore the thread's interrupt flag before wrapping a checked
  exception that is, or was caused by, an `InterruptedException`. The exceptions they throw are
  unchanged.
- **`TryXmlAdapter`** writes the cause's simple class name when a failure has no message, as
  `TryJsonbAdapter` does. Such a failure used to marshal to an empty element and come back as
  "Missing both `<value>` and `<error>`" (#641).

### Documentation

- **`Try.toResult(errorMapper)`** documents, and tests pin, that an exception thrown by the mapper
  propagates to the caller, which makes the mapper a valid place to call
  `NonFatal.rethrowIfFatal` (#536, #637).
- **`Resource` and `ReactorFun`** document where to apply `rethrowFatal()`, since neither has a
  rethrow point of its own (#539, #633).
- **Site** — blog `og:url` includes the base path and dates render in UTC (#543, #635); each page
  emits one set of Open Graph and Twitter tags (#636, #652); Gradle commands across the guides
  use the current project paths (#655, #658).

## [0.3.0] - 2026-11-21

Two Jackson lines. Spring Boot 4 and Spring Framework 7 default to Jackson 3, so dmx-fun now
ships one module per Jackson major, both actively maintained and producing the same JSON. The
release also completes JSON support for every core type, adds type-id handling for polymorphic
mappers, and brings a ten-chapter tutorial with a runnable sample.

### ⚠ Breaking changes

- **`fun-jackson` is renamed to `fun-jackson2`** (#552, #562). Every Jackson line now carries its
  major version in the name; `fun-jackson:0.2.0` stays on Maven Central. Migration:

  | | 0.2.x | 0.3.0 |
  |---|---|---|
  | Artifact | `codes.domix:fun-jackson` | `codes.domix:fun-jackson2` |
  | JPMS module / package | `dmx.fun.jackson` | `dmx.fun.jackson2` |
  | Spring Boot opt-out property | `dmx.fun.jackson.enabled` | `dmx.fun.jackson2.enabled` |

  The JSON shapes are unchanged.

### Added

- **`fun-jackson3` — Jackson 3 (`tools.jackson`) serializers and deserializers (new module)**,
  with the same JSON shapes as `fun-jackson2`, so documents travel between the two lines. Tested
  in CI against Jackson 3.0 to 3.3 (#553, #563). Policy recorded in ADR-024, now Accepted (#555, #565).
- **`fun-spring-boot`** — `DmxFunJackson3AutoConfiguration` registers the Jackson 3 module on
  Spring Boot 4 with no configuration (`dmx.fun.jackson3.enabled` to opt out); the Jackson 2
  auto-configuration becomes `DmxFunJackson2AutoConfiguration`. Both can be active at once (#554, #564).
- **`NonEmptySet` and `NonEmptyMap` in both Jackson lines** — a set is a JSON array and a map a
  JSON object, head first; empty input and `null` elements, keys or values fail with a databind
  exception (#576, #577, #593, #596).
- **Type ids for every dmx-fun value in both Jackson lines** — every serializer implements
  `serializeWithType`, so values work under default typing and `@JsonTypeInfo`; the id names the
  dmx-fun type under every id style. Payloads, elements, keys and values are written through the
  serializer of their declared type, honouring property formats and `@JsonSerialize(typing)`, as
  Jackson does for `List`, `Set` and `Map` (#595, #599).
- **`Guard`** — `allOf` / `anyOf` single-pass factories, `mapMessages`, `contramap(mapper,
  fieldName)`, `narrow`, `ofCatching` for throwing predicates, and `Guard<? super T>` variance on
  `and` / `or` / `andThen` (#506, #519).
- **`NonFatal` and `Try.rethrowFatal()`** — one definition of fatal throwables and a strict border
  that rethrows them after a capture, walking the cause chain and restoring the interrupt flag
  (#537, #538).
- **`fun-assertj`** — `NonEmptyListAssert`, `NonEmptySetAssert` and `NonEmptyMapAssert` (#579, #580,
  #589, #590).
- **Tutorial** — ten chapters that rewrite one `enroll` method from exceptions to signatures you
  can trust, backed by the compiled and tested `samples/enrollment-tutorial` module (#566–#571).

### Changed

- **`spring-boot-sample`** runs on Spring Boot 4 with `fun-jackson3` and no Jackson code of its own:
  no exclusions, no hand-written `ObjectMapper`, no deprecated converter (#564).
- **Compatibility matrices** — Jackson 2 refreshed to the latest patches of 2.14 to 2.23; Jackson 3
  added for 3.0 to 3.3 (#562, #563).
- Dependency bumps: Spring Framework 7.0.10, Spring Boot 4.1.2, Quarkus 3.40.1, Jackson 2.23.0,
  Jackson 3.3.0 (#562, #563, #587).

### Fixed

- **`NonFatal`** — the fatal check walks suppressed throwables with an identity set, so mutual
  suppression (`a` suppresses `b`, `b` suppresses `a`) no longer re-queues forever and starves a
  fatal sibling (#538).
- **`NonEmptySetAssert.containsExactlyInAnyOrder`** counts repeated expected elements (#590).
- **Security** — Dependabot alerts resolved across the Gradle build, plugin and test classpaths,
  including Guava forced over the Quarkus enforced platform (#587, #608).
- **Build** — the module-name lint no longer warns on `dmx.fun.jackson2` and `dmx.fun.jackson3`,
  whose names end in a digit on purpose (#597, #609).

## [0.2.0] - 2026-07-01

First-anniversary release. The headline additions are two new reactive modules —
`fun-reactor` (Project Reactor interop) and `fun-spring-webflux` (Spring WebFlux
adapters) — extending dmx-fun's railway-oriented style to `Mono`/`Flux` and HTTP.

### Added

- **`fun-reactor` — Project Reactor interop (new module):**
  - `Mono` interop — convert `Option`, `Result`, and `Try` to/from `Mono`, plus
    railway operators to stay on the Result/Try track inside reactive pipelines (#274).
  - `Flux` interop and Result railway operators — `sequence` (fail-fast) and
    `collectValidated` (error-accumulating) aggregation over a `Flux<Result>` (#473, #475).
- **`fun-spring-webflux` — Spring WebFlux adapters (new module):**
  - `WebfluxFun` maps `Option`, `Result`, `Try`, and `Validated` to a
    `Mono<ServerResponse>` for functional endpoints, with documented, overridable HTTP
    conventions (#275).
  - Accumulating and streaming `Flux` responses — `fromResultStream`,
    `fromResultStreamAccumulating`, and `stream` (NDJSON/SSE) (#482).
  - Customizable success responses via `SuccessHttpMapper` — e.g. `201 Created` with a
    `Location` header (#483).
  - `WebfluxProblem` renders failures as RFC 7807 `application/problem+json`
    `ProblemDetail` documents (#484).
  - `WebfluxEntity` maps outcomes to `Mono<ResponseEntity<…>>` for annotation
    controllers (`@RestController`) (#486).
- **`fun-spring-boot`** — auto-configures a default WebFlux `ProblemDetail`
  `ThrowableHttpMapper` bean, configurable and conditional (#485).
- **`Result`** — `mapCatching(CheckedFunction)`, a `map` variant that captures thrown
  checked exceptions as an `Err` (#476).
- **`NonEmptyList`** — `reduce(BinaryOperator)` and `joinToString(...)` (#477).

### Changed

- Dependency bumps: Spring Boot 4.1.0 (#490), Jackson 2.22.0 (#463), JUnit BOM 6.1.1
  (#468), Micrometer 1.17.0 and Micrometer Tracing 1.7.0 (#470), Quarkus 3.37.0 (#471),
  Hibernate Validator 9.1.1.Final (#487), PostgreSQL JDBC 42.7.12 (#491), jakarta-jaxb
  runtime patches (#489), Gradle wrapper 9.6.1 (#469).

### Removed

### Fixed

- **Build** — the aggregated Javadoc (`aggregateJavadoc`) now includes the `fun-reactor`
  and `fun-spring-webflux` modules; previously it failed to resolve modules because
  `fun-spring-boot`'s `module-info` requires `dmx.fun.spring.webflux` (#497).

## [0.1.0] - 2026-05-10

### Added

- **Interoperability audit — cross-type conversions for all core types:**
  - **`Either`** — `toOptional()`, `stream()`, `toTry(leftMapper)`, `match(onLeft, onRight)` (#288);
    `flatMapLeft(Function)` as the left-track counterpart to `flatMap`;
    `getRightOrElse`, `getRightOrElseGet`, `getLeftOrElse`, `getLeftOrElseGet` fallback
    extractors symmetric with `Option.getOrElse`; `streamLeft()` as the left-track
    counterpart to `stream()` (#434).
  - **`Option`** — `fromEither(Either<L,R>)` static factory (complement of `Either.toOption()`);
    `toFuture()` — `Some(v)` → `completedFuture(v)`, `None` → `failedFuture(NoSuchElementException)` (#294).
  - **`Result`** — `fromEither(Either<E,V>)` static factory; `toOptional()` — `Ok(v)` →
    `Optional.ofNullable(v)`, `Err` → `Optional.empty()` (#296).
  - **`Try`** — `fromEither(Either<L,R>, leftMapper)` static factory; `toOptional()` — `Success(v)` →
    `Optional.of(v)`, `Failure` → `Optional.empty()`; `ofNullable(T)` factory;
    `match(onSuccess, onFailure)` terminal void fold (#297).
  - **`Lazy`** — `toOptional()`, `toEither()`, `toEither(errorMapper)` — safe conversions that
    force evaluation and capture exceptions as `Left` (#290).
  - **`Resource`** — `useAsEither(body, onError)` as the `Either`-integrated counterpart of
    `useAsResult`; acquires, applies body returning `Either<E, R>`, and maps any infrastructure
    `Throwable` through `onError`, eliminating `Try<Either<E, R>>` nesting (#295).
  - **`Validated`** — `toOptional()`; `fromEither(Either<E,A>)` static factory; `fromOptional(Optional<A>, errorIfEmpty)` static factory symmetric with `fromOption` (#298).
  - **`Accumulator`** — `toOptional()`, `stream()`, `toEither()`, `liftResult(result, okLog, errLog)`,
    `liftEither(either, rightLog, leftLog)` — completes the `lift*` family alongside the existing
    `liftOption` and `liftTry` (#287).
  - **`Guard`** — `checkToEither(value)`, `checkToTry(value)`, `checkToOptional(value)` —
    interop methods returning `Either`, `Try`, and `Optional` respectively (#289).
  - **`NonEmptyList`** — `fromOptional(Optional<? extends T>)`, `sequenceTry()`, `sequenceEither()`,
    `sequenceResult()` — fail-fast sequencing over the list elements (#291).
  - **`NonEmptyMap`** — `fromOptional(Optional<Map<K,V>>)`, `collector(keyMapper, valueMapper)`,
    `toStream()`, `mapValuesWithKey(BiFunction<K,V,R>)`, `sequenceOption()`, `sequenceTry()`,
    `sequenceEither()`, `sequenceResult()` (#292).
  - **`NonEmptySet`** — `fromOptional(Optional<Set<T>>)`, `collector()`, `toStream()`,
    `sequenceOption()`, `sequenceTry()`, `sequenceEither()`, `sequenceResult()` (#293).

### Changed

### Removed

### Fixed

- **`Either` — null-safety and left-track symmetry (#434):**
  - `map` and `mapLeft` now throw `NullPointerException` with message `"mapper returned null"` when
    the mapper returns `null`, consistent with `flatMap`.
  - Null-eager validation added to all new left-track methods.
- **`Try` — API consistency and correctness (#384, #419):**
  - `getOrThrow()` now rethrows `Error` subclasses directly instead of wrapping them in
    `RuntimeException`.
  - `filter(Predicate, Supplier)` eagerly validates both arguments with `requireNonNull`, matching
    the contract of `filter(Predicate, Function)`.
  - `fromResult` and `fromEither` signatures widened to covariant bounds
    (`Result<? extends V, ? extends Throwable>`, `Either<? extends L, ? extends R>`) and
    reimplemented with exhaustive switch pattern matching.
- **`Option` — null-check gaps and type-safety (#432):**
  - `map2`/`map3`/`map4` combiner null contract aligned with `map` and `flatMap` — a
    null-returning combiner now throws `NullPointerException`.
  - `ofNullable` misuse corrected; `sequenceCollector` type corrected; raw casts removed.
- **`Result` — null-safety (#423):**
  - `flatMap` now rejects a null mapper return value with `NullPointerException`.
  - `filter` now rejects a null `errorIfFalse` argument eagerly.
  - Additional null-check gaps closed; `toOptional()` contract documentation corrected.
- **`Validated` — null-safety (#428):**
  - Null-checks added on all function arguments; bounded wildcards tightened; NPE messages
    made uniform across the type.
- **`Guard` — nullable contract and API symmetry (#427):**
  - `checkToOptional` now uses `Optional.ofNullable` to prevent NPE on null inputs.
  - Nullable contract documented; API symmetry gaps filled.
- **`Lazy` — correctness (#431):**
  - Duplicated rethrow logic deduplicated; NPE messages aligned with the rest of the library.
- **`Resource` — null contracts (#433):**
  - Null contracts enforced throughout; NPE messages polished to be uniform.
- **`NonEmptyMap` — sequencing correctness:**
  - `sequenceOption` now uses `fromMapUnsafe` internally; collector null-guard branches covered.

## [0.0.15] - 2026-05-04

### Added

- **`fun-quarkus` module — Quarkus transaction support (#127, #128, #129):**
  - `TxResult` and `TxTry` — CDI beans that execute a `Result<V,E>`- or `Try<V>`-returning
    supplier inside a JTA-managed transaction and roll back when the return value represents
    a failure, avoiding the silent-commit problem of Quarkus's `@Transactional` with
    functional return types.
  - `TxResult.executeNew()` and `TxTry.executeNew()` — REQUIRES_NEW semantics: suspends any
    active transaction, starts an independent one, and resumes the original after the action
    finishes; commits or rolls back independently of the outer transaction.
  - `@TransactionalResult` and `@TransactionalTry` — CDI interceptor binding annotations
    backed by `TransactionalDmxInterceptor`; same rollback contract as the programmatic
    variants, annotation-driven style comparable to Quarkus's own `@Transactional`.
  - Both annotations accept a `Transactional.TxType value()` attribute (default `REQUIRED`)
    covering all six JTA propagation types:
    - `REQUIRED` — join an existing transaction or start a new one.
    - `REQUIRES_NEW` — always suspend any active transaction and start a fresh one.
    - `MANDATORY` — require an active transaction; throw `TransactionalException` if none.
    - `SUPPORTS` — join if a transaction is active; otherwise run without one.
    - `NOT_SUPPORTED` — suspend any active transaction and run without one; resume after.
    - `NEVER` — throw `TransactionalException` if a transaction is active.
  - Interceptor resolves `TxType` from method-level annotation first, then class-level,
    defaulting to `REQUIRED`; both annotation types route to a single interceptor class
    via the shared `@DmxTransactionalBinding` meta-binding (CDI §2.7.1.1).
  - `quarkus-arc` and `quarkus-narayana-jta` declared `compileOnly`; ships
    `META-INF/quarkus-extension.properties` so Quarkus build tools automatically add
    the deployment artifact to the augmentation classpath — no explicit deployment
    dependency needed.
  - Tested against Quarkus 3.11.3, 3.21.4, 3.31.4, and 3.35.1 via CI compatibility
    matrix; integration tests run against a real PostgreSQL instance via Quarkus Dev
    Services (Testcontainers).
- **`fun-http` module — `java.net.http.HttpClient` wrapper (#253):**
  - `DmxHttpClient` — wraps the JDK `HttpClient` and returns `Result<T, HttpError>` instead
    of throwing; all HTTP and network failures become typed `Err` values.
  - `HttpError` sealed type with variants for network failures, non-2xx responses, and
    deserialization errors.
- **`fun-jakarta-jaxb` module — Jakarta/JAXB serialization (#233):**
  - `JsonbAdapters` — Jakarta JSON-B adapters for `Option`, `Result`, `Try`, `Either`, and
    `Validated`; register once with `JsonbConfig` for full round-trip support.
  - Jakarta JSON-B 3.x declared `compileOnly`.
- **`fun-jakarta-validation` module — Jakarta Validation integration (#262):**
  - `DmxConstraintViolation` and supporting types integrate Jakarta Validation 3.x / 4.x
    constraint violations with `Validated<E, A>` for accumulating validation errors.
  - Jakarta Validation 3.x declared `compileOnly`.
- **`fun-tracing` module — Micrometer Tracing integration (#307):**
  - `DmxTracing` — wraps a Micrometer `Tracer` and creates spans around `Try`- and
    `Result`-returning suppliers; failure outcomes are tagged on the active span.
  - `fun-spring-boot` auto-registers a `DmxTracing` bean when Micrometer Tracing is on
    the classpath, requiring zero configuration.
  - Micrometer Tracing declared `compileOnly`.
- **`fun-observation` module — Micrometer Observation API integration (#330):**
  - `DmxObservation` — wraps a Micrometer `ObservationRegistry` and records observations
    around `Try`- and `Result`-returning suppliers; failure outcomes are tagged on the
    active observation.
  - Micrometer Observation declared `compileOnly`.
- **`fun-bom` — Bill of Materials (#306):**
  - Published to Maven Central; import the BOM in `dependencyManagement` to align all
    `dmx.fun` module versions without specifying each individually.
- **CycloneDX SBOM published to Maven Central (#308):**
  - Each published module ships a `*-cyclonedx.json` SBOM alongside the JAR and sources.

### Changed

- **Repository directory structure reorganized into logical groups (#341):**
  - `core/` — `lib`, `assertj`
  - `serialization/` — `jackson`, `jakarta-jaxb`, `jakarta-validation`
  - `observability/` — `micrometer`, `tracing`, `observation`
  - `frameworks/` — `spring`, `spring-boot`, `quarkus`
  - `protocols/` — `http`
  - `samples/` — `samples`, `spring-boot-sample`
  - All Gradle project references, CI workflow paths, and documentation updated accordingly.
- **`fun-resilience4j` — dependencies consolidated via `resilience4j-bom` (#321):**
  - Per-artifact version strings replaced with a `platform("io.github.resilience4j:resilience4j-bom")
    dependency; version is now managed in one place and guaranteed to be consistent across
    all Resilience4J artifacts.
- **`fun-spring` — `readOnly` attribute and propagation contract (#284, #285):**
  - `TxResult`, `TxTry`, and `TxValidated` accept `TransactionDefinition.PROPAGATION_REQUIRES_NEW`
    and `readOnly` flags; declarative annotations `@TransactionalResult` etc. honor Spring's
    `@Transactional` propagation contract in all edge cases; test coverage strengthened.
- **Spring Boot upgraded to 4.0.6 (#310).**
- **Gradle wrapper upgraded to 9.5.0 (#339).**

### Fixed

- **`fun-micrometer` / `fun-tracing` / `fun-observation` — high-cardinality `exception` tag
  eliminated (#316):**
  - The default `exception` tag used `getClass().getSimpleName()`, producing an unbounded
    number of tag values when arbitrary third-party exceptions appear at runtime — a
    violation of Micrometer's low-cardinality contract. A configurable `exceptionClassifier`
    function now maps each exception to a bounded label; the built-in default maps all
    `Throwable` subclasses to `"exception"` unless overridden.
- **`fun-quarkus` — `STATUS_MARKED_ROLLBACK` treated as active transaction:**
  - `hasActiveTransaction()` previously only matched `STATUS_ACTIVE`; after `setRollbackOnly()`
    the status transitions to `STATUS_MARKED_ROLLBACK`, causing REQUIRED to start a new
    transaction instead of joining, MANDATORY to throw, and NEVER to silently succeed.
    Both statuses are now recognized as an active, joinable transaction.
- **`fun-quarkus` — `Error` and infrastructure failures in `executeJoined`:**
  - `executeJoined` now catches `RuntimeException | Error` (previously only `RuntimeException`)
    so JVM errors such as `OutOfMemoryError` also mark the joined transaction rollback-only
    before rethrowing.
  - `setRollbackOnlyQuietly()` now wraps and rethrows `SystemException` instead of silently
    swallowing it; when a `setRollbackOnly()` failure coincides with an application
    exception, the infrastructure exception is attached as a suppressed exception so neither
    failure is lost.
- **`fun-jackson` — null exception message and `Tuple2` null elements (#279):**
  - `Failure` serialization now handles a `null` exception message without throwing NPE.
  - `Tuple2` deserializer guards against null first/second elements.
- **`fun-assertj` — angle brackets preserved in error messages (#278):**
  - Generic type names such as `Result<V, E>` were stripped of angle brackets in assertion
    failure messages; the formatter now escapes them correctly.

## [0.0.14] - 2026-04-22

### Added

- **`fun-spring` module — Spring transaction support (#124, #125, #126):**
  - `TxResult`, `TxTry`, `TxValidated` — programmatic wrappers that execute a supplier in a
    managed transaction and roll back when the return value is an error/failure/invalid outcome.
  - `@TransactionalResult`, `@TransactionalTry`, `@TransactionalValidated` — AOP annotations
    backed by `DmxTransactionalAspect`; same rollback contract as the programmatic variants.
  - All three wrappers accept an optional `TransactionDefinition` for explicit propagation,
    isolation, timeout, and read-only control.
  - `spring-tx` and `spring-context` declared `compileOnly`; Spring 6.0.x, 6.1.x, 6.2.x, and
    7.0.x are tested in CI on every pull request that touches the `spring/` module.
- **`fun-spring-boot` module — Spring Boot autoconfiguration (#247):**
  - `DmxFunSpringAutoConfiguration` auto-registers `TxResult`, `TxTry`, `TxValidated`, and
    `DmxTransactionalAspect` (when `aspectjweaver` is present) with zero configuration.
  - `DmxFunModule` registered as a bean so Spring Boot's `JacksonAutoConfiguration` applies it
    automatically to the `ObjectMapper` — all dmx-fun types serialize to JSON without any extra
    wiring (opt-out: `dmx.fun.jackson.enabled=false`).
  - `OptionHandlerMethodReturnValueHandler` — Spring MVC return value handler:
    `Option.some(v)` → HTTP 200 with `v` as body; `Option.none()` → HTTP 404 with empty body.
  - `ResultHandlerMethodReturnValueHandler` (#268) — Spring MVC return value handler for
    `Result<V,E>`, `Try<V>`, and `Validated<E,A>`: success/ok/valid → HTTP 200 with the
    unwrapped value as body; failure/err/invalid → HTTP 500 with the error/cause as body.
    Body serialization is delegated to `RequestResponseBodyMethodProcessor` so Jackson,
    content negotiation, and message converters all behave as normal.
  - Both MVC handlers are independently togglable via
    `dmx.fun.mvc.option-handler.enabled` and `dmx.fun.mvc.result-handler.enabled`.
  - All beans guarded by `@ConditionalOnMissingBean`; each individually disabled via
    `application.properties`; all properties documented in
    `META-INF/additional-spring-configuration-metadata.json` for IDE autocompletion.
  - Spring Boot 3.3.x, 3.4.x, 3.5.x, and 4.0.x tested in CI.
- **`fun-micrometer` module — automatic metrics for `Try` and `Result` (#231):**
  - `DmxMicrometer` — wraps a `MeterRegistry` and records counters, timers, and failure metrics.
  - `DmxMetered` — decorator that applies `DmxMicrometer` to any `Try`- or `Result`-returning
    supplier; success/failure outcomes are tagged and reported automatically.
  - Micrometer declared `compileOnly`; Micrometer 1.5.x–1.16.x tested in CI.
- **`fun-resilience4j` module — Resilience4J adapters (#223):**
  - `DmxRetry`, `DmxCircuitBreaker`, `DmxRateLimiter`, `DmxBulkhead` — each wraps the
    corresponding Resilience4J policy and exposes three execution methods:
    - `executeTry(supplier)` → `Try<V>`: policy rejection or call failure lands in `Failure`.
    - `executeResult(supplier)` → `Result<V, Throwable>`: any failure lands in `Err`.
    - `executeResultTyped(supplier)` → `Result<V, PolicyException>`: policy rejection becomes
      typed `Err`; call exceptions propagate as unchecked.
  - Resilience4J declared `compileOnly`; versions 2.0.2, 2.1.0, 2.2.0, 2.3.0, and 2.4.0
    tested via CI compatibility matrix on every pull request touching `resilience4j/`.
- **`Guard<T>` — composable null-safe predicate blocks (#230):**
  - `Guard.of(Predicate)` — wraps a predicate as a `Guard`.
  - `Guard.nonNull()` — built-in guard that rejects `null` values.
  - `and(Guard)`, `or(Guard)`, `negate()` — boolean combinators.
  - `andThen(Guard)` — short-circuit composition: skips the second guard when the first fails.
  - Integrates with `Validated` for accumulating validation errors via `Guard.validate`.
- **`Accumulator<E, A>` — value with an accumulated side-channel (#226):**
  - `Accumulator.of(value, accumulated)` / `Accumulator.pure(value)` factory methods.
  - `map(Function)`, `mapAccumulated(Function)`, `flatMap(Function)` — standard functor /
    monad operations on both channels.
  - `tell(E)` — appends a single entry to the accumulated channel.
- **`Resource<T>` — functional managed resource (#224):**
  - `Resource.of(acquire, release)` — pairs acquisition and guaranteed release in one value.
  - `use(Function)` — opens the resource, applies the function, closes the resource; always
    releases even when the function throws.
  - `useAsResult(Function)` → `Result<R, Throwable>` — captures any exception as `Err`.
  - `map(Function)`, `flatMap(Function)`, `mapTry(CheckedFunction)` — compose resources
    without breaking the acquire-release guarantee.
- **`NonEmptyMap<K, V>` and `NonEmptySet<T>` (#225):**
  - Non-empty collection types guaranteed at compile time.
  - Factory methods, accessors, transformation operations, and `Map`/`Set` interop.
- **`Try.timeout(Duration)` (#228):**
  - Executes a `CheckedSupplier` on a virtual thread with a wall-clock deadline.
  - Returns `Failure(TimeoutException)` when the deadline is exceeded; interrupts the virtual
    thread cleanly.
- **`Validated.combine3` and `combine4` (#227):**
  - `combine3(v1, v2, v3, combiner, errorCombiner)` and the four-argument variant — extend the
    existing `combine` applicative to three and four independent `Validated` values,
    accumulating all errors when more than one branch is `Invalid`.
- **`Option.zipWith` and `Option.flatZip` (#229):**
  - `zipWith(Option<B>, BiFunction<A,B,C>)` — combines two `Option` values with a function,
    returning `None` if either is absent.
  - `flatZip(Function<A, Option<B>>)` — chains a value-producing function and keeps both the
    original and derived values in a `Tuple2`.
- **`NonEmptyList.first()` and `NonEmptyList.last()` via `SequencedCollection` (#260):**
  - `NonEmptyList` now implements `SequencedCollection<T>`; `first()` and `last()` provide
    guaranteed-non-null head and tail access.
- **`Results`, `Options`, `Tries` collector façades (#254):**
  - `Results.collector()`, `Options.collector()`, `Tries.collector()` — `Collector` instances
    that accumulate a stream of containers into a single container of a list, with fail-fast
    or accumulating semantics depending on the type.
  - `Result.groupingBy(Function)`, `Option.toOptional()` collector, `NonEmptyList.collector()`
    — additional `Collector` overloads for standard Java interop.
- **`fun-assertj` — fluent assertions for `Resource`, `Guard`, and `Accumulator` (#252):**
  - `DmxFunAssertions.assertThat(Resource<T>)` — `isAcquired()`, value-level assertions.
  - `DmxFunAssertions.assertThat(Guard<T>)` — `accepts(value)`, `rejects(value)`.
  - `DmxFunAssertions.assertThat(Accumulator<E,A>)` — `hasValue(A)`, `hasAccumulated(E...)`.
- **`spring-boot-sample` module (#261):**
  - End-to-end Spring Boot demo: `ItemController` returning `Option`, `Result`, and `Try`
    directly from controller methods; `ItemService` with `@TransactionalResult`; Testcontainers
    integration tests verifying the full HTTP → service → database round-trip.
- **Build — JPMS test-patching extracted into shared convention plugin (#248):**
  - `dmx-fun.java-module` convention plugin now centralizes the JPMS `--patch-module`
    and `--add-reads` configuration required to compile tests in the module; each subproject
    no longer needs to duplicate this boilerplate in its own `build.gradle`.

### Fixed

- **`fun-resilience4j` — `Error` subclasses no longer wrapped in `executeResultTyped`:**
  - `DmxBulkhead`, `DmxCircuitBreaker`, and `DmxRateLimiter` each had a `catch (Throwable t)`
    that wrapped JVM errors (e.g. `OutOfMemoryError`, `StackOverflowError`) in
    `RuntimeException`. A `catch (Error e) { throw e; }` clause is now inserted before the
    `Throwable` catch so fatal JVM errors are always rethrown unchanged.
- **`fun-resilience4j` — `requires static dmx.fun.assertj` removed from production
  `module-info.java`:** AssertJ is test-only; the production module descriptor no longer
  declares a dependency on it.
- **`ResultHandlerMethodReturnValueHandler.supportsReturnType` gated on delegate capability:**
  - The handler previously claimed `Result`, `Validated`, and `Try` unconditionally. It now
    requires `delegate.supportsReturnType(returnType)` to also return `true`, ensuring the
    handler only activates when the underlying body-writing delegate is present and capable.

## [0.0.13] - 2026-04-12

### Breaking Changes

- **Package renamed from `codes.domix.fun` to `dmx.fun`:** all import statements must be
  updated. Module descriptor renamed to `dmx.fun`; artifact group/coordinates unchanged.

### Added

- **`Either<L, R>` — disjoint union type:**
  - Sealed interface with `Left<L, R>` and `Right<L, R>` implementations.
  - `map(Function)` / `mapLeft(Function)` / `flatMap(Function)` — standard functor / monad
    operations on the right channel.
  - `fold(Function, Function)` — collapses either branch into a single value.
  - `peek(Consumer)` / `peekLeft(Consumer)` — side-effect hooks.
  - `swap()` — exchanges left and right channels.
  - `toOption()` / `toResult()` / `toValidated()` — interop with other dmx-fun types.
  - Full `@NullMarked` coverage.
- **`NonEmptyList<T>` — non-empty list guaranteed at compile time (#122):**
  - `of(T head, List<? extends T> tail)` and `singleton(T)` factory methods.
  - `fromList(List<T>)` — returns `Option<NonEmptyList<T>>`; empty list produces `None`.
  - `head()`, `tail()`, `size()`, `toList()` accessors.
  - `map(Function)` — transforms all elements, preserving non-emptiness.
  - `concat(NonEmptyList)` — concatenates two non-empty lists.
  - Interop with `Validated` for error accumulation via `Validated.invalidNel`.
- **`Try.recover` and `Try.recoverWith` typed overloads (#118):**
  - `recover(Class<E>, Function<E, Value>)` — recovers only from a specific exception type.
  - `recoverWith(Class<E>, Function<E, Try<Value>>)` — same but returns a new `Try`.
  - Both overloads ignore failures whose exception does not match the given type.
- **`Option` / `Result` — eager and lazy `orElse` overloads (#123):**
  - `Option.orElse(Option<Value>)` — returns `this` if `Some`, otherwise the given alternative.
  - `Option.orElse(Supplier<Option<Value>>)` — lazy variant; supplier not called when `Some`.
  - `Result.orElse` / `Result.orElse(Supplier)` equivalents on the error channel.
- **`Validated` collectors (#117):**
  - `Validated.collector()` — `Collector` that accumulates a `Stream<Validated<E, A>>` into a
    single `Validated<NonEmptyList<E>, List<A>>`.
  - `Validated.traverseCollector(Function)` — map-then-collect in one pass.
- **`fun-jackson` module — Jackson serialization support:**
  - `DmxFunModule` — Jackson `Module` that registers serializers and deserializers for all
    dmx-fun types; register once with `ObjectMapper.registerModule(new DmxFunModule())`.
  - `Option<T>`: `Some` serializes as `{"value": ...}`, `None` as `{}`.
  - `Result<V, E>`: `Ok` as `{"ok": ...}`, `Err` as `{"err": ...}`.
  - `Try<V>`: `Success` as `{"value": ...}`, `Failure` as `{"error": "..."}`.
  - `Either<L, R>`: `Left` as `{"left": ...}`, `Right` as `{"right": ...}`.
  - `Validated<E, A>`, `Tuple2/3/4`, `NonEmptyList<T>`: full round-trip support.
  - Tested against Jackson 2.17.x through 2.21.x.
- **`fun-assertj` module — fluent AssertJ custom assertions (#116):**
  - `DmxFunAssertions.assertThat(Option<T>)` — `isSome()`, `isNone()`, `hasSomeValue(T)`.
  - `DmxFunAssertions.assertThat(Result<V, E>)` — `isOk()`, `isError()`, `hasOkValue(V)`.
  - `DmxFunAssertions.assertThat(Try<V>)` — `isSuccess()`, `isFailure()`, `hasSuccessValue(V)`.
  - `DmxFunAssertions.assertThat(Validated<E, A>)` — `isValid()`, `isInvalid()`.
  - `DmxFunAssertions.assertThat(Tuple2/3/4)` — per-slot value assertions.
  - Tested against AssertJ 3.21.x through 3.27.x.
- **`samples/` subproject — runnable examples (#52):**
  - One executable `*Sample.java` class per type: `OptionSample`, `ResultSample`, `TrySample`,
    `EitherSample`, `ValidatedSample`, `LazySample`, `TupleSample`, `NonEmptyListSample`,
    `CheckedInterfacesSample`, `JacksonSample`.
  - `AssertJSampleTest` — JUnit 5 test class demonstrating all `fun-assertj` assertions.

### Changed

- **Build — convention plugins extracted (#156):**
  - `dmx-fun.java-base` — applies `java-library`, JaCoCo, JUnit 5, AssertJ test dependencies.
  - `dmx-fun.java-module` — extends base with `mavenPublishing`, signing, JSpecify dependency,
    `issueManagement`, and `ciManagement` metadata.
- **POM metadata improved for all modules (#209):**
  - `name` and `description` updated to reflect each module's identity.
  - `issueManagement` pointing to the GitHub issue tracker added to all published modules.
  - `ciManagement` pointing to GitHub Actions added to all published modules.
- **CI — multi-module Maven Central publication (#157, #172):**
  - Root-level `publishToMavenCentral` task now publishes `lib`, `jackson`, and `assertj`
    modules in a single pipeline run.
  - Separate `publish-snapshot.yml` workflow publishes `*-SNAPSHOT` builds on push to `main`.
  - `publish.yml` skips automatically when the version ends with `-SNAPSHOT` (#201).
  - `publish-snapshot.yml` uses `publishToMavenCentral` (not the generic `publish` task) (#203).
- **CI — GitHub Actions upgraded to v6 and path filters expanded (#196).**
- **CI — compatibility matrices added:** AssertJ 3.21–3.27 (#194); Jackson 2.17–2.21 (#174).
- **Java version centralized** in `libs.versions.toml`; Jackson updated to 2.21.2.

### Fixed

- `Try.toEither` now guards against a `null` value inside `Success`.
- `Either.flatMap` now validates that the mapper does not return `null`.

### Documentation

- **Full Developer Guide published** — 9 core type pages (Option, Result, Try, Either,
  Validated, Lazy, Tuples, NonEmptyList, CheckedInterfaces) plus Jackson and AssertJ
  integration pages, each with a link to its runnable sample.
- **Contributing & Maintainer guide** — 4 new pages: contributing, pipelines, release process,
  module conventions (#212).
- **README rewritten** (#206) — Maven Central badges, type overview table, quick example,
  documentation link.
- **Homepage redesigned** (#211) — type grid, modules section, install snippets.

## [0.0.12] - 2026-04-06

### Added

- **`CompletableFuture` adapters for `Try` and `Result` (#49):**
  - `Try.fromFuture(CompletableFuture<V>)` — wraps a future outcome as `Try<V>`;
    `CompletionException` is unwrapped to its cause where possible; `CancellationException`
    is captured as a failure as-is.
  - `Result.fromFuture(CompletableFuture<V>)` — wraps as `Result<V, Throwable>`.
  - `toFuture()` on both `Try` and `Result` — converts to an already-completed
    `CompletableFuture`; failures become exceptionally-completed futures.
  - Duplicated future-unwrapping logic consolidated via shared helper.
- **`Lazy<T>` — lazily evaluated, memoized value (#51):**
  - `Lazy.of(Supplier<T>)` — defers evaluation until first access.
  - `get()` — evaluates the supplier exactly once and caches the result; if the supplier
    throws, the exception is captured and rethrown on every subsequent call.
  - `map(Function<T, R>)` — transforms the deferred value without forcing evaluation.
  - `fromFuture(CompletableFuture<T>)` — wraps a future as a `Lazy<Try<T>>`.
  - Fully `@NullMarked`; memoization is exception-safe using an internal `Try` state.
- **`zip3` / `zipWith3` / `map3` on `Option`, `Result`, and `Try` (#69):**
  - `zip3(a, b, c)` — combines three containers into a `Tuple3` if all are present/successful.
  - `zipWith3(a, b, c, TriFunction)` — combines three containers using a custom combiner.
  - `Option.map3` / `Result.map3` / `Try.map3` static variants.
  - `TriFunction<A, B, C, R>` top-level `@FunctionalInterface` added as a prerequisite.
- **`zip4` / `zipWith4` / `map4` on `Option`, `Result`, and `Try` (#70):**
  - `zip4(a, b, c, d)` — combines four containers into a `Tuple4`.
  - `zipWith4(a, b, c, d, QuadFunction)` — combines four containers using a custom combiner.
  - `QuadFunction<A, B, C, D, R>` top-level `@FunctionalInterface` added as a prerequisite.
- **`Try.flatMapError` (#114):**
  - `flatMapError(Function<? super Throwable, ? extends Try<? extends Value>>)` — dual of
    `flatMap`, operating on the failure channel; allows recovery from a `Failure` by running
    another fallible computation.
  - If the mapper itself throws or returns `null`, the exception is captured as a new
    `Failure` (mirrors `recoverWith` behaviour).

### Changed

- **`Bicontainer<Value, Error>` shared interface (#72):**
  - Common combinators (`fold`, `getOrElse`, `getOrElseGet`, `getOrThrow`, `peek`,
    `peekError`, `toOption`, `toResult`) extracted from `Result` and `Validated` into
    `Bicontainer`, eliminating duplicated implementations.
  - `Containers.requireNonNullResult` utility wired internally to guard callback return
    values consistently across both types.
- **`sequence` and `traverse` migrated to Stream Gatherers (#81):**
  - `Gatherer.ofSequential()` replaces `Collector.of()` and manual iterator loops in
    `Option`, `Result`, and `Try`.
  - Short-circuit semantics on first `None` / `Err` / `Failure` are preserved via the
    integrator returning `false`.
  - `Iterable` overloads delegate to their `Stream` counterparts via
    `StreamSupport.stream(iterable.spliterator(), false)`.
  - `Try.sequence` retains `Collections.unmodifiableList` (not `List.copyOf`) to preserve
    `null` elements produced by `Try.run()`.

### Refactored

- **`Validated.product()` — record-pattern switch (#82):**
  - Double-nested `switch` replaced with a local `record Pair<X, Y>` and a single
    exhaustive pattern-matching `switch`; improves readability and eliminates one level of
    indentation.
- **`Validated.traverse(Iterable)` — stream pipeline (#83):**
  - Anonymous `Iterator` inner class replaced with a
    `StreamSupport.stream(...).map(...).iterator()` pipeline; removes the manual
    `Iterator` import.

### Fixed

- Orphaned Javadoc block for the removed `isError()` method deleted from `Result`.

## [0.0.11] - 2026-03-20

### Added

- **`Validated<E, A>` — applicative error-accumulating validation type (#47):**
  - Sealed interface with two implementations: `Valid<E, A>` and `Invalid<E, A>`.
  - `Validated.valid(A)` / `Validated.invalid(E)` factory methods.
  - `map(Function)`, `mapError(Function)`, `flatMap(Function)` — standard functor / monad
    operations on the success channel.
  - `combine(Validated, BiFunction, BinaryOperator)` — merges two `Validated` values
    applicatively, accumulating errors from both sides when both are `Invalid`.
  - `fold(Function, Function)` — collapses either branch to a single value.
  - `getOrElse(A)` / `getOrElseGet(Supplier)` / `getOrThrow(Function)` — terminal extractors.
  - `peek(Consumer)` / `peekError(Consumer)` — side-effect hooks without altering the value.
  - `toOption()` / `toResult(Supplier)` — interop with `Option` and `Result`.
  - `sequence(Iterable)` / `traverse(Iterable, Function)` — collect a set of `Validated`
    values into a single `Validated<E, List<A>>`, accumulating all errors.
  - `fromOption(Option, Supplier)` — lifts an `Option` into `Validated`.
  - Full `@NullMarked` coverage; null guards on all callbacks and their return values.
- **Checked functional interfaces promoted to top-level types (#48):**
  - `CheckedFunction<T, R>` — `Function`-like interface whose `apply` method declares
    `throws Exception`; enables wrapping legacy checked-exception APIs.
  - `CheckedSupplier<T>` — `Supplier`-like with `throws Exception`.
  - `CheckedConsumer<T>` — `Consumer`-like with `throws Exception`.
  - `CheckedRunnable` — `Runnable`-like with `throws Exception`.
  - All four interfaces are `@NullMarked` and `@FunctionalInterface`.
- **`Tuple3<A, B, C>` and `Tuple4<A, B, C, D>` (#50):**
  - Immutable `@NullMarked` records with null-guarded compact constructors.
  - `of(...)` static factory methods.
  - `mapFirst` / `mapSecond` / `mapThird` (/ `mapFourth` for `Tuple4`) — apply a function
    to a single slot and return a new tuple with the remaining slots unchanged.
  - `map(TriFunction)` / `map(QuadFunction)` — collapse all elements into a single value.
- **`TriFunction<A, B, C, R>` and `QuadFunction<A, B, C, D, R>` (#50):**
  - `@NullMarked @FunctionalInterface` types required by `Tuple3.map` and `Tuple4.map`.
  - Also serve as building blocks for the planned `zip3` / `zip4` combinators (#69, #70).

### Changed

- **Java toolchain upgraded from 24 to 25 (#78):** `lib/build.gradle` toolchain and all
  three CI workflow files (`gradle.yml`, `publish.yml`, `pages.yml`) updated to
  `java-version: '25'`.
- **CI workflow triggers optimized (#56):**
  - `gradle.yml`: top-level `paths` filter removed from the `pull_request` trigger; a
    preliminary `changes` job using `dorny/paths-filter@v3` was added so that the `build`
    and `dependency-submission` jobs skip via `if:` conditions instead of the workflow not
    running at all — this keeps required status checks satisfied on PRs that touch
    unrelated files.
  - `publish.yml` and `pages.yml`: `paths` filters added / completed; `gradlew` and
    `gradlew.bat` included as trigger paths in both `gradle.yml` and `publish.yml`.

## [0.0.10] - 2026-03-08

### Added
- **`Try` — sequence & traverse combinators:**
  - `sequence(Iterable<Try<V>>)` and `sequence(Stream<Try<V>>)` — collect a homogeneous
    set of `Try` values into a single `Try<List<V>>`, failing fast on the first `Failure`.
  - `traverse(Iterable<A>, Function<A, Try<B>>)` and `traverse(Stream<A>, Function<A, Try<B>>)` —
    map-then-collect in one pass, failing fast on the first `Failure` produced by the mapper.
- **`Try` — null-safety hardening:** `@NullMarked` added to the class; null guards added
  throughout; `recoverWith` now validates that the callback does not return `null`.
- **`Result` — Stream collectors:**
  - `stream()` instance method — returns a single-element `Stream<Value>` for `Ok`, empty
    for `Err`; enables composing `Result` values with the Stream API.
  - `toList()` static `Collector` — accumulates `Stream<Result<V,E>>` into
    `Result<List<V>,E>`; returns the first `Err` found after consuming all elements (not
    fail-fast; use `sequence(Stream)` for short-circuit behaviour).
  - `partitioningBy()` static `Collector` → `Result.Partition<V,E>` — splits a
    `Stream<Result<V,E>>` into two unmodifiable lists: `oks` and `errors`, in encounter order.
  - `Result.Partition<V,E>` nested record — typed container produced by `partitioningBy()`;
    compact constructor defensively copies both lists via `List.copyOf` and null-checks inputs.
- **`Result.fromOptional(Optional<V>)`** — converts a present `Optional` to `Ok` and an
  empty `Optional` to `Err(NoSuchElementException)`.
- **`Try.fromOptional(Optional<V>, Supplier<Throwable>)`** — converts a present `Optional`
  to `Success` and an empty `Optional` to `Failure` using the provided exception supplier.

### Changed
- `Try.sequence` / `Try.traverse` use `Collections.unmodifiableList` instead of
  `List.copyOf` so that `Success(null)` values (produced by `Try.run()`) are preserved
  in the collected list.
- `Result.partitioningBy()` refactored to a single-pass accumulator: each element is
  routed directly to `oks` or `errors` during accumulation instead of buffering all
  `Result` elements and partitioning in a second pass at finisher time.

### Fixed
- `Result.toList()` and `Result.partitioningBy()` now explicitly reject `null` stream
  elements with `NullPointerException`, matching the contract of `sequence()` and
  `traverse()`.
- `Try.filter` Javadocs corrected: null-handling notes are now scoped to the `Success`
  path; existing `Failure` instances are documented as returned unchanged; the behaviour
  when `errorFn` returns `null` (wrapped as `Failure(NPE)`) is distinguished from passing
  a `null` predicate (throws NPE directly).
- `Result.toList()` Javadoc updated to explicitly state that all stream elements are
  consumed before the finisher scans for the first `Err`.

## [0.0.9] - 2026-03-01

### Added
- JPMS module descriptor (`module-info.java`): module `codes.domix.fun` requires
  `org.jspecify` and exports `codes.domix.fun`.
- `ModuleTest`: verifies module name, exported packages, declared dependencies,
  and absence of unintended exports via `ModuleFinder`.

## [0.0.8] - 2026-03-01

### Changed
- Version bump; no functional changes.

## [0.0.7] - 2026-03-01

### Added
- **`Result` — six new combinators:**
  - `recover(Function<Error, Value>)` — converts `Err` to `Ok` via a rescue function.
  - `recoverWith(Function<Error, Result<Value, Error>>)` — like `recover` but the
    rescue function returns a full `Result`.
  - `or(Supplier<Result<Value, Error>>)` — lazy fallback to an alternative `Result`
    on `Err`.
  - `flatMapError(Function<Error, Result<Value, NewError>>)` — dual of `flatMap`,
    operating on the error channel.
  - `swap()` — exchanges the `Ok` and `Err` channels.
  - `getOrElseGetWithError(Function<Error, Value>)` — derives a fallback value from
    the error itself (named to avoid overload ambiguity with `getOrElseGet(Supplier)`).
- **JSpecify null-safety annotations** on `Result`: the type is `@NullMarked`; only
  `getOrNull()` is annotated `@Nullable`.
- **GitHub Actions publish workflow** (`.github/workflows/publish.yml`): publishes
  to Maven Central on push to `main` when the version in `gradle.properties` does
  not yet have a corresponding git tag. Creates an annotated tag and a GitHub Release
  with auto-generated release notes.
- `Option.some(null)` now throws `NullPointerException` (Javadoc updated to match).

### Changed
- `Ok.value` is now **non-null**: the compact constructor enforces
  `Objects.requireNonNull` and `Result.ok(null)` throws `NullPointerException`.
- `Err.error` is now **non-null**: same enforcement; `Result.err(null)` throws
  `NullPointerException`.
- All callbacks that return a value (`recover`, `recoverWith`, `or`, `flatMapError`,
  `getOrElseGet`, `getOrElseGetWithError`) now validate that the return value is
  non-null and throw `NullPointerException` if the callback returns `null`.
- `toOption()` on `Ok` uses `Option.some()` instead of `Option.ofNullable()`,
  consistent with the non-null contract.
- `getOrElseGet(Function<Error, Value>)` renamed to `getOrElseGetWithError` to
  eliminate overload ambiguity with `getOrElseGet(Supplier<Value>)`.

### Fixed
- Javadoc build errors in `Ok`, `Err`, and `Try.Failure` compact constructors:
  `@throws` tags moved from record-level Javadoc (invalid) to compact-constructor
  Javadoc (valid).
- `Option.exceptionSupplier` returning `null` no longer causes a `NullPointerException`
  with a misleading stack trace; the case is now handled explicitly.

## [0.0.6] and earlier

Initial development: `Result`, `Try`, `Option`, and `Tuple2` types; interoperability
between all four types; monadic laws test suite (Spock); Java 24 toolchain; Maven
Central publication setup.

[Unreleased]: https://github.com/domix/dmx-fun/compare/v0.4.0...HEAD
[0.4.0]: https://github.com/domix/dmx-fun/compare/v0.3.1...v0.4.0
[0.3.1]: https://github.com/domix/dmx-fun/compare/v0.3.0...v0.3.1
[0.3.0]: https://github.com/domix/dmx-fun/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/domix/dmx-fun/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/domix/dmx-fun/compare/v0.0.15...v0.1.0
[0.0.15]: https://github.com/domix/dmx-fun/compare/v0.0.14...v0.0.15
[0.0.14]: https://github.com/domix/dmx-fun/compare/v0.0.13...v0.0.14
[0.0.13]: https://github.com/domix/dmx-fun/compare/v0.0.12...v0.0.13
[0.0.12]: https://github.com/domix/dmx-fun/compare/v0.0.11...v0.0.12
[0.0.11]: https://github.com/domix/dmx-fun/compare/v0.0.10...v0.0.11
[0.0.10]: https://github.com/domix/dmx-fun/compare/v0.0.9...v0.0.10
[0.0.9]: https://github.com/domix/dmx-fun/compare/v0.0.8...v0.0.9
[0.0.8]: https://github.com/domix/dmx-fun/compare/v0.0.7...v0.0.8
[0.0.7]: https://github.com/domix/dmx-fun/compare/v0.0.6...v0.0.7
