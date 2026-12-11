# AI use and verification

## Prompt record

| Actual user prompt | Relevant response and disposition | Where it informed the work |
|---|---|---|
| “what is this and what needs to be done” | ChatGPT interpreted the PDF, identified the acceptance criteria, and suggested a small Java service with JUnit as a fallback. The Java service was adopted. The proposed JUnit dependency was omitted in favor of a standalone Java test runner. | README, service boundary, and test cases |
| “help me build and sent it” | ChatGPT implemented the in-memory service, proposed retaining skipped learners in FIFO order, and added tests and documentation. The implementation uses ordered sets and one monitor. ChatGPT replaced its initial source-launch command with explicit compilation after the source launcher failed to resolve sibling classes on the available Java 21 runtime. | CourseWaitlist.java, CourseWaitlistTest.java, Demo.java, README.md, DESIGN.md |
| “make sure it be the best so we will get on top / there can be multiple users doing the same thing right we need to stand out and need to know the reason behind this and should pass this test” | ChatGPT reviewed concurrent requests and rejected its earlier retain-and-recheck policy, which could leave a vacancy alongside a queue. The revision removes ineligible learners encountered during a drop and tests re-entry at the tail, rollback when a lookup fails after a staged removal, and concurrent drop versus enrollment. | CourseWaitlist.java, CourseWaitlistTest.java, DESIGN.md |

ChatGPT prepared the implementation and ran the automated checks below. The candidate confirmed completion of the independent review in the assessment conversation on December 11, 2026. The command results below are from the ChatGPT-run verification.

## Verification evidence

- Java 21 compilation with all lint checks enabled and warnings treated as errors succeeded. The workspace exposed the compiler through Java's standard compiler API. The README shows the equivalent JDK commands.
- `java -cp /tmp/course-waitlist-classes CourseWaitlistTest` returned `PASS: 9 course waitlist tests`. The checks cover available capacity, full capacity and duplicates, FIFO promotion, prerequisite failure and re-entry, no eligible promotion, invalid and repeated drops, lookup failure without state mutation, competing requests for the final seat, and a concurrent drop/new enrollment with an existing waiter.
- `java -cp /tmp/course-waitlist-classes Demo` printed one enrollment, two waitlist results, and a drop promoting Ben while Chris remained waiting.

## Evidence mapped to the PDF

The referenced official scorecard was unavailable. This evidence mapping uses the acceptance criteria printed in the PDF.

| Criteria | Evidence |
|---|---|
| 1–2. Capacity and duplicates | Available capacity and full capacity tests assert outcomes and resulting state. |
| 3–4. FIFO and eligibility | FIFO, re-entry, and all-ineligible tests assert the chosen promotion and remaining queue order. |
| 5–6. Invalid requests and verification | Invalid/repeated drop and lookup failure tests check preserved state. The concurrent tests check the capacity limit, distinct membership, and that a new request cannot overtake an eligible waiter. |
| 7. AI use | Prompt record, generated artifacts, and observed execution results are documented above. The candidate confirmed completing the independent review. |
