# Design specification

## Service boundary

One `CourseWaitlist` instance owns the enrollment state of one offering with a fixed positive capacity. Its caller supplies a local prerequisite lookup. The learner is eligible if the lookup confirms completion of the offering's prerequisite.

| Operation | Contract |
|---|---|
| `enroll(learnerId)` | Returns enrolled, waitlisted, already enrolled, already waitlisted, ineligible, or invalid ID. |
| `drop(learnerId)` | Drops an enrolled learner and reports any promoted learner. Unknown and waitlisted learners return `NOT_ENROLLED`. Invalid IDs return `INVALID_LEARNER_ID`. |
| `snapshot()` | Returns an immutable, consistent view of capacity, enrollments, and the queue in insertion order. |

IDs are case-sensitive. Null, blank, and externally padded IDs are invalid. Duplicate requests return the existing status. A previously enrolled learner can request enrollment again after dropping.

## State and promotion

Two insertion-ordered sets track enrolled and waitlisted IDs. A learner appears at most once and can never be in both sets. Enrolled count never exceeds capacity. Simultaneous requests are ordered by acquisition of the service's monitor.

An eligible new learner receives an available seat or joins the tail. On a valid drop, the service checks current eligibility in queue order, promotes the first eligible learner, and removes that learner from the queue. An ineligible learner encountered by the scan is skipped and removed. If they regain eligibility, they may request enrollment again. If nobody qualifies, the queue is empty and the seat remains vacant. Consequently, a nonempty waitlist implies the course is full. This prevents new requests from taking a seat ahead of an existing eligible waiter and makes the re-entry rule explicit.

Eligibility lookup completes before the drop mutates state. If the lookup throws, the operation propagates the error and preserves enrollment and the queue.

## Concurrency, persistence, and limits

One monitor serializes each request and snapshot within the instance. The prerequisite lookup must be fast, side-effect-free, and safe for concurrent use by its owner. External changes to eligibility are outside this monitor. Membership and insertion take expected constant time. A drop scans and may stage removals for up to the entire waitlist, holding the lock while checking eligibility.

State is process-local and lost on restart. There is no waitlist withdrawal operation or automatic promotion when prerequisite data changes. A future feature requiring multiple processes would need persistent state and atomic enrollment/promotion across those processes.
