import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class CourseWaitlistTest {
    public static void main(String[] args) throws Exception {
        availableCapacity();
        fullCapacityAndDuplicateRequests();
        fifoPromotion();
        prerequisiteFailureAndRecovery();
        allWaitlistedLearnersIneligible();
        invalidAndRepeatedDrops();
        eligibilityLookupFailure();
        concurrentEnrollment();
        concurrentDropAndEnrollment();
        System.out.println("PASS: 9 course waitlist tests");
    }

    private static void availableCapacity() {
        var course = eligibleCourse(2);
        expect(CourseWaitlist.EnrollmentResult.ENROLLED, course.enroll("a"));
        expect(new CourseWaitlist.Snapshot(2, List.of("a"), List.of()), course.snapshot());
    }

    private static void fullCapacityAndDuplicateRequests() {
        var course = eligibleCourse(1);
        course.enroll("a");
        expect(CourseWaitlist.EnrollmentResult.WAITLISTED, course.enroll("b"));
        expect(CourseWaitlist.EnrollmentResult.ALREADY_ENROLLED, course.enroll("a"));
        expect(CourseWaitlist.EnrollmentResult.ALREADY_WAITLISTED, course.enroll("b"));
        expect(new CourseWaitlist.Snapshot(1, List.of("a"), List.of("b")), course.snapshot());
    }

    private static void fifoPromotion() {
        var course = eligibleCourse(1);
        course.enroll("a");
        course.enroll("b");
        course.enroll("c");
        expect(promoted("b"), course.drop("a"));
        expect(new CourseWaitlist.Snapshot(1, List.of("b"), List.of("c")), course.snapshot());
        expect(promoted("c"), course.drop("b"));
        expect(new CourseWaitlist.Snapshot(1, List.of("c"), List.of()), course.snapshot());
    }

    private static void prerequisiteFailureAndRecovery() {
        Set<String> completed = new HashSet<>(List.of("a", "b", "c", "d"));
        var course = new CourseWaitlist(1, completed::contains);
        expect(CourseWaitlist.EnrollmentResult.INELIGIBLE, course.enroll("missing"));
        course.enroll("a");
        expect(CourseWaitlist.EnrollmentResult.INELIGIBLE, course.enroll("missing"));
        course.enroll("b");
        course.enroll("c");
        course.enroll("d");
        completed.remove("b");
        expect(promoted("c"), course.drop("a"));
        expect(new CourseWaitlist.Snapshot(1, List.of("c"), List.of("d")), course.snapshot());
        completed.add("b");
        expect(CourseWaitlist.EnrollmentResult.WAITLISTED, course.enroll("b"));
        expect(new CourseWaitlist.Snapshot(1, List.of("c"), List.of("d", "b")), course.snapshot());
        expect(promoted("d"), course.drop("c"));
        expect(promoted("b"), course.drop("d"));
    }

    private static void allWaitlistedLearnersIneligible() {
        Set<String> completed = new HashSet<>(List.of("a", "b", "c"));
        var course = new CourseWaitlist(1, completed::contains);
        course.enroll("a");
        course.enroll("b");
        completed.remove("b");
        expect(new CourseWaitlist.DropResult(CourseWaitlist.DropStatus.DROPPED, Optional.empty()),
                course.drop("a"));
        expect(new CourseWaitlist.Snapshot(1, List.of(), List.of()), course.snapshot());
        expect(CourseWaitlist.EnrollmentResult.ENROLLED, course.enroll("c"));
        expect(new CourseWaitlist.Snapshot(1, List.of("c"), List.of()), course.snapshot());
    }

    private static void invalidAndRepeatedDrops() {
        var course = eligibleCourse(1);
        course.enroll("a");
        course.enroll("b");
        var initial = course.snapshot();
        expect(CourseWaitlist.EnrollmentResult.INVALID_LEARNER_ID, course.enroll(null));
        expect(CourseWaitlist.EnrollmentResult.INVALID_LEARNER_ID, course.enroll(" a"));
        expect(new CourseWaitlist.DropResult(CourseWaitlist.DropStatus.INVALID_LEARNER_ID,
                Optional.empty()), course.drop(" "));
        expect(new CourseWaitlist.DropResult(CourseWaitlist.DropStatus.NOT_ENROLLED,
                Optional.empty()), course.drop("b"));
        expect(initial, course.snapshot());
        expect(promoted("b"), course.drop("a"));
        expect(new CourseWaitlist.DropResult(CourseWaitlist.DropStatus.NOT_ENROLLED,
                Optional.empty()), course.drop("a"));
        expect(new CourseWaitlist.Snapshot(1, List.of("b"), List.of()), course.snapshot());
    }

    private static void eligibilityLookupFailure() {
        Set<String> failureIds = new HashSet<>();
        Set<String> ineligibleIds = new HashSet<>();
        var course = new CourseWaitlist(1, id -> {
            if (failureIds.contains(id)) {
                throw new IllegalStateException("Prerequisite lookup failed");
            }
            return !ineligibleIds.contains(id);
        });
        course.enroll("a");
        course.enroll("b");
        course.enroll("c");
        var initial = course.snapshot();
        failureIds.add("c");
        ineligibleIds.add("b");
        try {
            course.drop("a");
            throw new AssertionError("Expected prerequisite lookup to fail");
        } catch (IllegalStateException expected) {
            expect("Prerequisite lookup failed", expected.getMessage());
        }
        expect(initial, course.snapshot());
    }

    private static void concurrentEnrollment() throws Exception {
        var course = eligibleCourse(1);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> enrollTogether(course, "a", ready, start));
            var second = executor.submit(() -> enrollTogether(course, "b", ready, start));
            expect(true, ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            expect(Set.of(CourseWaitlist.EnrollmentResult.ENROLLED,
                    CourseWaitlist.EnrollmentResult.WAITLISTED),
                    new HashSet<>(List.of(first.get(5, TimeUnit.SECONDS),
                            second.get(5, TimeUnit.SECONDS))));
            var snapshot = course.snapshot();
            expect(1, snapshot.enrolled().size());
            expect(1, snapshot.waitlisted().size());
            expect(Set.of("a", "b"), Set.of(snapshot.enrolled().get(0), snapshot.waitlisted().get(0)));
        } finally {
            executor.shutdownNow();
        }
    }

    private static void concurrentDropAndEnrollment() throws Exception {
        var course = eligibleCourse(1);
        course.enroll("a");
        course.enroll("b");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var drop = executor.submit(() -> {
                awaitStart(ready, start);
                return course.drop("a");
            });
            var enrollment = executor.submit(() -> enrollTogether(course, "c", ready, start));
            expect(true, ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            expect(promoted("b"), drop.get(5, TimeUnit.SECONDS));
            expect(CourseWaitlist.EnrollmentResult.WAITLISTED, enrollment.get(5, TimeUnit.SECONDS));
            expect(new CourseWaitlist.Snapshot(1, List.of("b"), List.of("c")), course.snapshot());
        } finally {
            executor.shutdownNow();
        }
    }

    private static CourseWaitlist.EnrollmentResult enrollTogether(CourseWaitlist course, String id,
            CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        awaitStart(ready, start);
        return course.enroll(id);
    }

    private static void awaitStart(CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        expect(true, start.await(5, TimeUnit.SECONDS));
    }

    private static CourseWaitlist eligibleCourse(int capacity) {
        return new CourseWaitlist(capacity, Set.of("a", "b", "c")::contains);
    }

    private static CourseWaitlist.DropResult promoted(String id) {
        return new CourseWaitlist.DropResult(CourseWaitlist.DropStatus.DROPPED, Optional.of(id));
    }

    private static void expect(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
