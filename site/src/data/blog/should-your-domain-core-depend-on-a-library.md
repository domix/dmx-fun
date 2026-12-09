---
title: "Should Your Domain Core Depend on a Library?"
description: "The rule says the domain depends on nothing. Then someone proposes Result in an aggregate's signature. Here is what the rule protects, which dmx-fun types belong inside the domain core, which stay in the adapters, and the cost you accept by letting a pre-1.0 library into every signature."
pubDate: 2026-12-08
author: "domix"
authorImage: "https://gravatar.com/avatar/797a8fc41feef42d4bc41aff8cecb986d6f3fbbc157e49a65b2d5a5b6cd42640?s=200"
category: "Article"
tags: ["Domain-Driven Design", "Architecture", "Hexagonal Architecture", "Aggregates", "Result", "Java", "Design"]
image: "https://images.pexels.com/photos/9943046/pexels-photo-9943046.jpeg"
imageCredit:
    author: "cottonbro studio"
    authorUrl: "https://www.pexels.com/@cottonbro/"
    source: "Pexels"
    sourceUrl: "https://www.pexels.com/photo/stone-archway-on-mountain-9943046/"
---

Every team that takes domain-driven design seriously ends up with the same rule on the
whiteboard: **the domain depends on nothing.** No Spring, no JPA, no HTTP client, no JSON. The
core is plain Java, and everything else points inward.

Then someone opens a pull request where an aggregate method returns `Result<Order, OrderError>`,
and the import at the top of the file reads `dmx.fun.Result`. A reviewer asks the obvious
question: is that not a dependency?

It is. I maintain the library in that import, so I have an interest in the answer, and I still
think the question deserves a straight one. This post is my answer: what the rule protects, what
I would let into a domain core, what I would keep out, and what it costs.

---

## What the rule protects

"Depends on nothing" is shorthand. Nobody reads it as "no `java.util.List`" or "no
`java.time.Instant`". The rule exists so the domain keeps three properties:

1. **It runs without infrastructure.** A unit test builds an aggregate with `new` and calls a
   method. No container, no database, no network.
2. **It changes for business reasons only.** A new ORM version or a move from REST to messaging
   does not touch it.
3. **It reads in the language of the business.** The types in a signature are things a domain
   expert would recognise.

So the useful test for any dependency is not "is it a library?" but "does it break one of the
three?". A persistence annotation breaks the second. A `ResponseEntity` breaks the third. A
logging facade usually breaks none, which is why it rarely starts this argument.

Run the test on the core `fun` module:

- It has **one dependency**, JSpecify, which is annotations only. There is no reflection, no
  I/O, no thread pool and no configuration.
- Its types are **immutable values**: sealed interfaces and records, the same building blocks a
  value object is made of.
- It gives names to things the domain already has: an operation that the business can reject, a
  value that may be absent, a list that is never empty.

That puts it in the same category as `Optional` and `List`: vocabulary, not infrastructure. The
first two properties hold. The third depends on how you use it, and that is where the rest of the
post goes.

---

## One aggregate, before and after

Here is a `ship` operation the way most of us wrote it first:

```java
public void ship() {
    if (status == Status.SHIPPED) {
        throw new IllegalStateException("order already shipped");
    }
    if (status != Status.PAID) {
        throw new OrderNotPaidException(id);
    }
    this.status = Status.SHIPPED;
    this.shippedAt = Instant.now();
}
```

Read only the signature: `void ship()`. It says nothing about the two ways the business refuses
to ship, and one of the two is reported with an exception type that also means "this is a bug".
The caller learns the rules by reading the body, or in production.

Now the same rules as values:

```java
public sealed interface OrderError {
    record NoLines(OrderId id) implements OrderError {}
    record NotPaid(OrderId id) implements OrderError {}
    record AlreadyShipped(OrderId id, Instant shippedAt) implements OrderError {}
}

public record Order(OrderId id, NonEmptyList<OrderLine> lines, Status status) {

    public Order {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(lines, "lines");
        Objects.requireNonNull(status, "status");
    }

    public static Result<Order, OrderError> place(OrderId id, List<OrderLine> lines) {
        return NonEmptyList.fromList(lines)
            .<OrderError>toResult(new OrderError.NoLines(id))
            .map(nel -> new Order(id, nel, new Status.Pending()));
    }

    public Result<Order, OrderError> ship(Instant now) {
        return switch (status) {
            case Status.Paid _ -> Result.ok(new Order(id, lines, new Status.Shipped(now)));
            case Status.Pending _ -> Result.err(new OrderError.NotPaid(id));
            case Status.Shipped s -> Result.err(new OrderError.AlreadyShipped(id, s.at()));
        };
    }
}
```

Three things changed, and none of them is about the library:

- **The refusals have names.** `NotPaid` and `AlreadyShipped` are words the business uses. They
  are part of the ubiquitous language now, and they carry the data a caller needs to act.
- **An invariant moved into a type.** "An order has at least one line" is no longer a check that
  every method repeats. `NonEmptyList<OrderLine>` cannot hold zero lines, so only `place` has to
  deal with the empty case.
- **The clock is an argument.** `ship(Instant now)` is a pure function of the order and the
  time, which is what makes the test a one-liner.

The library contributed two words, `Result` and `NonEmptyList`. Everything else in those
signatures is yours.

---

## What goes in, what stays out

Not every type in the library belongs in the core. This is the split I would enforce in review:

| Type | In the domain core? | Why |
|---|---|---|
| `Result<V, E>` | Yes | A business operation that can be refused, with the refusal named. |
| `Validated<E, A>` | Yes | Building a value object or aggregate from several inputs, reporting every problem at once. |
| `Option<T>` | Yes | A concept the business treats as optional: a discount, a middle name. |
| `NonEmptyList`, `NonEmptySet`, `NonEmptyMap` | Yes | Cardinality invariants as types. |
| `Guard<T>` | Yes | A business rule as a value that can be named, composed and reused. |
| `Tuple2` to `Tuple4` | Rarely | A record with a domain name is almost always better. |
| `Try<T>` | No | It captures exceptions. An aggregate does not catch; it decides. |
| `Lazy<T>`, `Resource<T>` | No | Deferred evaluation and resource lifetimes are technical concerns. |
| Integration modules | No | `fun-spring`, `fun-jackson2`, `fun-jackson3`, Micrometer, Resilience4j: adapters by definition. |

`Try` is the one people get wrong. It belongs at the edge, where code you do not control throws:
a repository, an HTTP client, a parser. The adapter captures, lets fatal errors through, and
hands the application layer a value:

```java
Result<Option<Order>, ShipOrderError> load(OrderId id) {
    return Try.of(() -> orders.findById(id))
        .rethrowFatal()
        .toResult(ShipOrderError.StoreUnavailable::new);
}
```

If `Try` shows up inside an aggregate, something that throws has leaked into the domain, and the
fix is to move that call out, not to wrap it.

The integration modules are an easier case. The aggregate returns `Result`; whether that becomes
an HTTP 409, a rolled-back transaction or a counter tagged `NotPaid` is decided outside. The
domain should compile with only `codes.domix:fun` on its classpath, and a build that enforces it
is worth the ten minutes: a separate Gradle module, or an ArchUnit rule that forbids
`dmx.fun.spring..` and friends under your domain package.

---

## The application layer translates

The domain speaks `OrderError`. The use case has failure modes of its own: the order may not
exist, the store may be down. Those are not the aggregate's business, so the use case gets its
own error type and translates at the seam:

```java
public sealed interface ShipOrderError {
    record OrderNotFound(OrderId id) implements ShipOrderError {}
    record Rejected(OrderError reason) implements ShipOrderError {}
    record StoreUnavailable(Throwable cause) implements ShipOrderError {}
}

public Result<Order, ShipOrderError> handle(ShipOrder command) {
    return orders.findById(command.orderId())
        .<ShipOrderError>toResult(new ShipOrderError.OrderNotFound(command.orderId()))
        .flatMap(order -> order.ship(clock.instant()).mapError(ShipOrderError.Rejected::new))
        .map(orders::save);
}
```

`mapError` is the whole translation. The aggregate never learns that repositories exist, and the
controller never sees a domain rule it cannot turn into a response.

---

## Refusals are values, bugs are exceptions

Moving to `Result` does not mean nothing throws. The compact constructor above still calls
`Objects.requireNonNull`, and it should. The line between the two is the same one the business
would draw:

- **A refusal** is something a correct program must handle because a user or another system can
  cause it: shipping an unpaid order, exceeding a credit limit. It is a value, with a name, in
  the signature.
- **A bug** is a state the program should never reach: a null aggregate id, a status that the
  switch did not expect. It is an exception, it is not in the signature, and nobody recovers
  from it.

A domain where every method returns `Result<_, String>` "just in case" has lost this line. If
you cannot give the error a name a domain expert would recognise, it is probably not a refusal.

The same care applies to persistence. A field of type `Option<Discount>` is fine in a record
that an adapter maps by hand. In a JPA entity it is not: keep the field nullable and private,
and return `Option` from the accessor. The domain keeps its vocabulary, and the ORM keeps the
shape it understands.

---

## The cost

Here is the part a library author is tempted to skip.

**The coupling is wide.** A persistence framework touches your repositories. `Result` touches
every command on every aggregate, every factory, every use case that calls them. It is a small
dependency by weight and a large one by surface.

**The library is pre-1.0.** dmx-fun follows semantic versioning, and under 1.0 that means a minor
release may break compatibility. The 0.3.0 release did, although in the Jackson module and not in
the core. `Result`, `Option`, `Validated` and `NonEmptyList` have been the stable part of the
API, but stable so far is a track record, not a promise.

**Wrapping it does not help.** The reflex is to define your own `DomainResult` that delegates, so
the import appears once. You then maintain a second API, lose `flatMap` chains across the
boundary, and still depend on the library. If the dependency worries you that much, the better
answer is the next point.

**You can write it yourself.** A `Result` is a sealed interface with two records, and you can
write `map`, `flatMap` and `fold` in an afternoon. Whether that is the right call is the subject
of [Do You Need a Functional Library or Just Better Habits?](/dmx-fun/blog/library-vs-habits).
What you give up is everything around the type: error accumulation, the non-empty collections,
JSON, transactions that roll back on `Err`, assertions that read like the types.

So the decision comes down to a few questions:

- Will the refusals of this domain be modelled as values? If not, none of this applies, and
  exceptions with good names are a defensible choice.
- If yes, would you rather own those types or share them with the adapters that already know how
  to serialize, observe and test them?
- Can you pin the version with the BOM, read a changelog before upgrading, and absorb a
  mechanical migration if one comes?

Three yeses, and the import at the top of the aggregate is a fair trade. A no on the third, and
a hand-written `Result` in your own package is the better answer for now.

---

## In short

The rule was never "no imports". It is "no infrastructure, no reasons to change that the business
did not cause, and no words the business would not recognise". A small set of immutable types
passes that test, on three conditions: only the core module crosses the line, the error types are
named by the domain, and the team accepts a wide dependency on a library that has not reached 1.0.

---

## Further reading

- [Domain-Driven Design and Functional Programming: Allies or Rivals?](/dmx-fun/blog/ddd-and-functional-programming-allies-or-rivals)
  — how the tactical patterns of DDD map to functional tools.
- [Designing a Good Error Type](/dmx-fun/blog/designing-a-good-error-type) — sealed hierarchies
  that callers can act on.
- [Where to Put Validation: At the Boundary, Not in the Core](/dmx-fun/blog/validation-at-the-boundary-not-in-the-core)
  — what the core may assume once the boundary has done its job.
- [Should All Business Logic Be Pure?](/dmx-fun/blog/should-all-business-logic-be-pure) — where
  to stop.

---

*Found a bug or have a suggestion? Open an issue on [GitHub](https://github.com/domix/dmx-fun).*
