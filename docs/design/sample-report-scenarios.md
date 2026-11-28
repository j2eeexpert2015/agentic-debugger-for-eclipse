# Sample reports: scenarios to build (29 Nov)

Ayan (29 Nov 01:51): make sample reports that are good to look at, then work backwards: which programs and bugs
make a real agent run travel like that. The seven reports in [`docs/samples/`](../samples/) are made by the real
report code from **invented runs** (each says SAMPLE in its header). They show what to aim for; none was recorded.
Generator: `report/src/test/java/.../activity/SampleReports.java` (run `main` from the IDE; argument: output folder).

What makes a report good to look at, from these samples:

- **Several classes** (two to four columns in Sequence), so the moves show calls into other classes and back.
- **A mix of moves:** a call (step into), steps in the same method, a return to the caller, a resume to a second
  breakpoint.
- **A value that changes along the way** (highlighted "was ..." in the variables, and the "Value followed" bar
  with FIRST WRONG).
- **An expression that proves it** (`points > GOLD_MIN` false, `points >= GOLD_MIN` true): the agent's check, in the report.
- **A clear root cause line** with the source shown and highlighted.
- **Something unusual the report can show:** a breakpoint not hit (cache), a second request, a conditional breakpoint,
  a deep or recursive stack, a failing JUnit assertion with expected / actual.

## The seven scenarios

| # | Report | Program (to build) | Bug | How the agent travels | Report features it shows |
|---|---|---|---|---|---|
| 1 | Core Java: loyalty tier | `LoyaltyApplication` → `OrderProcessor.process` → `PointsCalculator.pointsFor` → `TierPolicy.tierFor` | `points > GOLD_MIN` instead of `>=`: exactly 1000 points gets SILVER | Breakpoint in `process`, step into `pointsFor`, step over, step into `tierFor`, two expressions, step out | 3 classes, call / step / return, tracked value `tier`, expressions, source |
| 2 | Core Java: mutable HashMap key | `WarehouseApplication` → `Warehouse.receive/report` → `Inventory.add/stockOf`; `Sku` with a mutable `code` used in `hashCode` | `rename()` changes the key's hash while it is in the map: stock 0 | Breakpoints at `add` and `stockOf`; `sku.hashCode()` before and after, `containsKey` false, the entry still there | Expressions as evidence, expanded object, "same object, different hash" |
| 3 | Core Java: recursion | `CatalogApplication` → `CategoryTree.count(node)` recursive over a category tree | Loop to `size() - 1`: the last child is skipped at every level | Conditional breakpoint (only the Tea branch), steps through the loop, step out to the parent call | Conditional breakpoint, repeated steps in one method, deep stack, values per step |
| 4 | Spring Boot: shipping twice | `ShopApplication`: `CheckoutController` → `CheckoutService` → `PricingService.addShipping`; `OrderEvents` `@EventListener` | Shipping added in the service and again in the event listener: 550 instead of 500 | HTTP request, breakpoint in service, the same breakpoint hit twice from two callers | HTTP request / response, two hits of one line from different stacks, Spring event |
| 5 | Spring Boot: cache key | `PriceApplication`: `PriceController` → `PriceService.priceFor` (`@Cacheable`) → `FxService.convert` | `@Cacheable(key = "#sku")` ignores the region: EU gets the US price | US request: both breakpoints hit; EU request: no pause (served from the cache), same response | Two requests, a breakpoint not reached ("waiting" in amber), the proxy frame, notObserved |
| 6 | JUnit: renewal date | `SubscriptionServiceTest.renewsOnLastDayOfFebruary` → `SubscriptionService.renew` → `BillingCalendar.nextRenewal` | `plusDays(30)` for a month: 31 Jan → 2 Mar instead of 28 Feb | Breakpoint in `renew`, step into the calendar, step over, two expressions (`plusMonths` vs `plusDays`), step out | JUnit launch and result (expected / was), date values changing |
| 7 | JUnit: top sellers order | `SalesReportTest.topThreeBySales` → `SalesReport.topThree` → `SalesAggregator.totals` | `Collectors.toMap` makes a `HashMap`: the sorted order is lost | Breakpoints in the aggregator and before the cut; expression on the map classes | Collections in variables, `LinkedHashMap -> HashMap` proof, failing assertion |

## Next (to agree)

1. Pick which of these to build as real programs in the test workspace (`examples/` stays unchanged; new projects
   or a new folder, to decide), each with its prompt.
2. Run the agent on each; compare its real report with the sample; adjust the program (not the report) until the
   run travels well.
3. Ideas for more: a `NullPointerException` from an `Optional` misuse (exception breakpoint), a `Comparator` that
   breaks the sort contract, a Spring `@Transactional` self-invocation (no transaction), a JPA lazy-loading surprise,
   a `ConcurrentModificationException`, a JUnit `@ParameterizedTest` where only one case fails.

## Noticed in the samples (report code, not changed)

- The "ROOT CAUSE" label in a Sequence box is dark red on red in the dark theme: hard to read (also in Agent Activity).
- In Sequence, the Selected panel's variables table gets narrow with long values (column headings break letter by letter).
- Recursion: the Sequence view shows the parent call (sample 3, pause 5) as a step in the same method; it cannot show
  the stack depth yet.
