---
title: "dmx-fun 0.3.1 — Fatal Errors and Interruptions at the Border"
description: "0.3.1 is a maintenance release: the Resilience4J and Micrometer adapters stop capturing fatal errors as failures, DmxRetry no longer retries an interrupted call, the interrupt flag survives every wrap, and fun-jakarta-jaxb gains an XML adapter for NonEmptyList."
pubDate: 2026-12-15
author: "domix"
authorImage: "https://gravatar.com/avatar/797a8fc41feef42d4bc41aff8cecb986d6f3fbbc157e49a65b2d5a5b6cd42640?s=200"
category: "Release"
tags: ["Release", "0.3.1", "Resilience4J", "Micrometer", "Try", "NonFatal", "JAXB", "Functional Programming"]
image: "https://images.unsplash.com/photo-1777583666778-4caefeac73f7?q=80&w=1170&auto=format&fit=crop"
imageCredit:
    author: "Tobias Westphal"
    authorUrl: "https://unsplash.com/@tobiaswestphal"
    source: "Unsplash"
    sourceUrl: "https://unsplash.com/photos/SrpHUjjKbX8"
---

`dmx-fun 0.3.1` is out. It is a maintenance release with one theme: what happens to fatal errors
and interruptions where the library captures a failure as a value.

0.3.0 introduced `NonFatal` and `Try.rethrowFatal()`, one definition of "fatal" for the whole
library. The integration modules had not adopted it. In 0.3.1 they do.

---

## ⚠ Two behaviour changes

### Fatal throwables are rethrown, not captured

`executeTry` and `executeResult` on the four Resilience4J adapters, and `recordTry` and
`recordResult` on `DmxMicrometer`, used to return every `Throwable` as a `Failure`. That
included the ones nobody should recover from:

```java
Try<Report> report = retry.executeTry(() -> buildReport(id));
// 0.3.0: an OutOfMemoryError came back as Failure(OutOfMemoryError)
// 0.3.1: it propagates
```

Now a `VirtualMachineError` or a `LinkageError` propagates as is. An `InterruptedException`
surfaces as a `CompletionException` whose cause is the original failure, with the thread's
interrupt flag restored, so a `catch (InterruptedException)` around the call will not see it.
`recordTry` still records the `failure` outcome, the duration and the exception counter before
it rethrows, so a fatal error is visible in your metrics.

If your code inspected a `Failure` for one of these throwables, it will now see them propagate.

### Resilience4J 2.0.x is no longer supported

When a thread is interrupted while a retry policy waits between attempts, Resilience4J 2.0.x
reports a `NullPointerException` and clears the interrupt flag. 2.1.0 fixed both, and it is the
new minimum. The compatibility matrix covers 2.1.0 to 2.4.0.

---

## An interrupted call is not retried

Resilience4J treats an `InterruptedException` like any other failed attempt. With a policy of
three attempts, an interrupted supplier ran three times, and the policy slept between them,
before anything noticed the request to stop.

`DmxRetry` now ends the retry on the attempt that was interrupted, whether the interruption is
the exception itself, sits in its cause chain or is one of its suppressed exceptions. Exceptions
that carry no interruption are retried as before.

---

## The interrupt flag survives the wrap

`Lazy.get()` and the `executeResultTyped` methods wrap a checked exception in a
`RuntimeException`. When that exception is, or was caused by, an `InterruptedException`, they now
restore the thread's interrupt flag first. The exceptions they throw have not changed.

---

## `NonEmptyList` in XML

`fun-jakarta-jaxb` had a JSON-B adapter for `NonEmptyList` and no JAXB one. Thanks to
[hanming5](https://github.com/hanming5), it now has both:

```java
@XmlJavaTypeAdapter(NonEmptyListXmlAdapter.class)
public NonEmptyList<String> tags;
```

```xml
<tags><item>a</item><item>b</item><item>c</item></tags>
```

An element without `<item>` children is rejected. With the default `Unmarshaller`, JAXB reports
that as a validation event and leaves the field `null`; set a `ValidationEventHandler` that
returns `false` to make it fail. The [JAXB guide](/dmx-fun/guide/jakarta-jaxb) has the details.

---

## Also in 0.3.1

- **`TryXmlAdapter`** writes the cause's class name when a failure has no message, instead of an
  empty element that could not be read back.
- **`Try.toResult(errorMapper)`** documents that an exception thrown by the mapper propagates,
  which makes the mapper a valid place to call `NonFatal.rethrowIfFatal`.
- **`Resource` and `ReactorFun`** document where to apply `rethrowFatal()`.

Three of these changes came from hanming5's first contributions to the project. Thank you.

See the [full changelog](https://github.com/domix/dmx-fun/blob/main/CHANGELOG.md) for the complete
list.

---

## Getting started

```kotlin
// Gradle (Kotlin DSL)
implementation(platform("codes.domix:fun-bom:0.3.1"))
implementation("codes.domix:fun")
implementation("codes.domix:fun-resilience4j")
```

```xml
<!-- Maven -->
<dependency>
    <groupId>codes.domix</groupId>
    <artifactId>fun</artifactId>
    <version>0.3.1</version>
</dependency>
```

Full Javadoc is at [/dmx-fun/javadoc/](/dmx-fun/javadoc/index.html).

---

*Found a bug or have a suggestion? Open an issue on [GitHub](https://github.com/domix/dmx-fun).*
