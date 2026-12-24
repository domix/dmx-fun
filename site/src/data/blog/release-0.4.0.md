---
title: "dmx-fun 0.4.0 — Even Coverage"
description: "0.4.0 brings every core type to the integrations that had left it out: Either in Spring MVC, WebFlux and Reactor, Validated in Quarkus transactions, NonEmptySet and NonEmptyMap in JSON-B and JAXB, and Lazy in AssertJ. Operations that the main types have in common now have the same names."
pubDate: 2026-12-24
author: "domix"
authorImage: "https://gravatar.com/avatar/797a8fc41feef42d4bc41aff8cecb986d6f3fbbc157e49a65b2d5a5b6cd42640?s=200"
category: "Release"
tags: ["Release", "0.4.0", "Either", "Validated", "Lazy", "Spring", "Quarkus", "Functional Programming"]
image: "https://images.unsplash.com/photo-1518736346281-76873166a64a?q=80&w=1170&auto=format&fit=crop"
imageCredit:
    author: "Michael Jasmund"
    authorUrl: "https://unsplash.com/@jasmund"
    source: "Unsplash"
    sourceUrl: "https://unsplash.com/photos/m_vEaZizd2s"
---

`dmx-fun 0.4.0` is out. Its theme is even coverage: a type that exists in the core should work
in every integration where it makes sense, and an operation that several types have should have
the same name in all of them.

Before this release, `Either` was a core type that Spring did not know how to return, `Validated`
could not decide a Quarkus transaction, and `NonEmptySet` had a Jackson serializer but no JSON-B
adapter. 0.4.0 closes those gaps.

---

## ⚠ Read this before upgrading

### `HttpError` has a new case

This is the one breaking change. When the deserializer passed to `DmxHttpClient.send` throws a
non-fatal exception or returns `null`, the error is now `DeserializationFailure` instead of
`NetworkFailure`:

```java
String message = switch (error) {
    case HttpError.ClientError e            -> "rejected: " + e.statusCode();
    case HttpError.ServerError e            -> "server failed: " + e.statusCode();
    case HttpError.Timeout e                -> "timed out";
    case HttpError.NetworkFailure e         -> "network: " + e.cause().getMessage();
    case HttpError.DeserializationFailure e -> "unreadable body";   // new in 0.4.0
};
```

A retry on network failures used to repeat a request whose body could never be read. Add the
case to every exhaustive `switch` over `HttpError`, and check the code that expected a
`NetworkFailure` for these errors. A fatal failure in the deserializer, such as an
`InterruptedException`, is rethrown and is not an `HttpError` at all.

### Three behaviour changes

- **`fun-observation` and `fun-tracing` rethrow fatal throwables.** `DmxObservation`,
  `DmxObserved`, `DmxTracing` and `DmxTraced` returned an `OutOfMemoryError` or an
  `InterruptedException` as a `Failure`. They now record the failure, close the observation or
  span, and rethrow it, as `fun-micrometer` does since 0.3.1. A fatal `Error` propagates as is.
  An `InterruptedException` surfaces as a `CompletionException` whose cause is the original, with
  the thread's interrupt flag set.
- **Spring MVC unwraps `Either`.** An application with `fun-spring-boot` and the Jackson module
  used to respond 200 with `{"right": ...}` or `{"left": ...}`. It now responds 200 with the right
  value or 422 with the left one. `dmx.fun.mvc.either-handler.enabled=false` keeps the old
  response.
- **Quarkus rolls back on `Invalid`.** A method that returns `Validated` in a class annotated with
  `@TransactionalResult` or `@TransactionalTry` used to commit an `Invalid`. It now rolls back.

### Supported Spring lines

A Spring line is supported while it supports Java 25, the version dmx-fun requires: Spring
Framework 6.2, 7.0 and 7.1, and Spring Boot 3.5, 4.0, 4.1 and 4.2. Spring Framework 6.0 and 6.1
and Spring Boot 3.3 and 3.4 are no longer tested.

---

## `Either` in the web layer

A Spring MVC controller can return an `Either`:

```java
@GetMapping("/orders/{id}")
Either<OrderProblem, Order> find(@PathVariable String id) {
    return orders.find(id);   // Right → 200, Left → 422
}
```

`Either` is neutral, so a `Left` is not necessarily an error:
`dmx.fun.mvc.either-handler.left-status` sets another status.

WebFlux does not unwrap the return value. There you convert a `Mono<Either<L, R>>` yourself, with
`WebfluxFun.fromEither` in a functional handler or `WebfluxEntity.fromEither` in a controller.
They follow the same convention, and an empty `Mono` responds 404:

```java
Mono<ServerResponse> find(ServerRequest request) {
    return WebfluxFun.fromEither(orders.find(request.pathVariable("id")));
}
```

In `fun-reactor`, `ReactorFun.toMono(either, leftMapper)` turns a `Left` into an error signal,
and `toMonoEither` turns an error signal or an empty `Mono` into a `Left`.

The core type caught up too. `Either.sequence` and `Either.traverse` stop at the first `Left`,
`zip` combines two right values, and `fromOptional`, `fromOption`, `fromResult` and `fromTry`
build an `Either` from the other types:

```java
Either<String, List<Integer>> ports = Either.traverse(lines, Config::parsePort);
```

The [Either guide](/dmx-fun/guide/either) and the [Spring guide](/dmx-fun/guide/spring) have the
details.

---

## The same names for the same operations

`Option`, `Result`, `Try` and `Validated` grew up at different times, and it showed: an operation
had one name in a type and another, or none, in the next. Now:

- `Result` and `Try` have `zipWith`, `map2` and `map3`, as `Option` did. `Validated` does not: it
  accumulates errors, so it keeps `combine`, which takes the function that merges them.
- `Try` has `peek` and `peekError`, which do the same as `onSuccess` and `onFailure`.
- `Validated` has `recover`, `recoverWith` and `orElse`.
- `NonEmptyList` has `filter` and `sequenceOption`, as `NonEmptySet` and `NonEmptyMap` already
  did. It also has `flatMap`, which never gives an empty list.
- `Lazy` has `zip`, `zipWith` and `sequence`. Nothing is evaluated until the result is.

No existing method was removed or renamed.

---

## `Validated` in Quarkus transactions

`fun-spring` could commit or roll back a transaction according to a `Validated`. `fun-quarkus`
now can too, with `TxValidated` for programmatic use and `@TransactionalValidated` for the
interceptor: the transaction commits on `Valid` and rolls back on `Invalid` or an exception.
See the [Quarkus guide](/dmx-fun/guide/quarkus).

---

## `NonEmptySet` and `NonEmptyMap` in JSON-B and JAXB

`fun-jakarta-jaxb` has adapters for both. In JSON a set is an array and a map an object, as in
the Jackson modules; in XML a set has `<item>` children and a map `<entry>` children. Empty input
is rejected.

This release also fixes the adapters registered with `DmxFunJsonbAdapters.all()`. Yasson ignored
them for values written on their own, in a list or inside another dmx-fun value. A field such as
`Option<String>` still needs `@JsonbTypeAdapter`, as the
[JAXB guide](/dmx-fun/guide/jakarta-jaxb) explains.

---

## `LazyAssert`

`fun-assertj` covers `Lazy`:

```java
assertThat(config).isNotEvaluated();
assertThat(config).hasValue(expected);   // evaluates it
```

`isEvaluated` and `isNotEvaluated` only observe; `hasValue`, `hasValueSatisfying` and `failsWith`
evaluate the `Lazy` if needed.

---

## Also in 0.4.0

- **`fun-spring-boot` works on the module path.** The auto-configurations failed at startup in a
  modular application; the `--add-opens` arguments are no longer needed.
- **The transaction interceptors keep an interruption.** In `fun-spring` and `fun-quarkus`, the
  thread's interrupt flag is set after the rollback when the method was interrupted.
- **`Lazy.get()` restores the interrupt flag on every call**, not only on the first one.
- **`NonFatal.restoreInterruptIfPresent(Throwable)`** is public, for code that wraps a checked
  exception in an unchecked one.
- **The conventions are now tests.** ArchUnit rules check nullness annotations, sealed types,
  adapter registration and the handling of fatal throwables in every module. They found the
  defect in `fun-observation` and `fun-tracing` on their first run.
  [ADR-026](/dmx-fun/adr/adr-026-architecture-rules/) lists them.

See the [full changelog](https://github.com/domix/dmx-fun/blob/main/CHANGELOG.md) for the complete
list.

---

## Getting started

```kotlin
// Gradle (Kotlin DSL)
implementation(platform("codes.domix:fun-bom:0.4.0"))
implementation("codes.domix:fun")
implementation("codes.domix:fun-spring-boot")
```

```xml
<!-- Maven -->
<dependency>
    <groupId>codes.domix</groupId>
    <artifactId>fun</artifactId>
    <version>0.4.0</version>
</dependency>
```

Full Javadoc is at [/dmx-fun/javadoc/](/dmx-fun/javadoc/index.html).

---

*Found a bug or have a suggestion? Open an issue on [GitHub](https://github.com/domix/dmx-fun).*
