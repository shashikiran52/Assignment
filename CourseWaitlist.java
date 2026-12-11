import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/** In-memory enrollment for one offering. */
public final class CourseWaitlist {
    public enum EnrollmentResult {
        ENROLLED, WAITLISTED, ALREADY_ENROLLED, ALREADY_WAITLISTED,
        INELIGIBLE, INVALID_LEARNER_ID
    }

    public enum DropStatus { DROPPED, NOT_ENROLLED, INVALID_LEARNER_ID }

    public record DropResult(DropStatus status, Optional<String> promotedLearner) {}

    public record Snapshot(int capacity, List<String> enrolled, List<String> waitlisted) {}

    private final int capacity;
    private final Predicate<String> prerequisiteMet;
    private final LinkedHashSet<String> enrolled = new LinkedHashSet<>();
    private final LinkedHashSet<String> waitlisted = new LinkedHashSet<>();

    public CourseWaitlist(int capacity, Predicate<String> prerequisiteMet) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.capacity = capacity;
        this.prerequisiteMet = Objects.requireNonNull(prerequisiteMet);
    }

    public synchronized EnrollmentResult enroll(String learnerId) {
        if (isInvalidId(learnerId)) {
            return EnrollmentResult.INVALID_LEARNER_ID;
        }
        if (enrolled.contains(learnerId)) {
            return EnrollmentResult.ALREADY_ENROLLED;
        }
        if (waitlisted.contains(learnerId)) {
            return EnrollmentResult.ALREADY_WAITLISTED;
        }
        if (!prerequisiteMet.test(learnerId)) {
            return EnrollmentResult.INELIGIBLE;
        }
        if (enrolled.size() < capacity) {
            enrolled.add(learnerId);
            return EnrollmentResult.ENROLLED;
        }
        waitlisted.add(learnerId);
        return EnrollmentResult.WAITLISTED;
    }

    public synchronized DropResult drop(String learnerId) {
        if (isInvalidId(learnerId)) {
            return new DropResult(DropStatus.INVALID_LEARNER_ID, Optional.empty());
        }
        if (!enrolled.contains(learnerId)) {
            return new DropResult(DropStatus.NOT_ENROLLED, Optional.empty());
        }

        // Stage removals so a failed lookup leaves both sets unchanged.
        List<String> ineligible = new ArrayList<>();
        String promoted = null;
        for (String waiting : waitlisted) {
            if (prerequisiteMet.test(waiting)) {
                promoted = waiting;
                break;
            }
            ineligible.add(waiting);
        }

        enrolled.remove(learnerId);
        ineligible.forEach(waitlisted::remove);
        if (promoted != null) {
            waitlisted.remove(promoted);
            enrolled.add(promoted);
        }
        return new DropResult(DropStatus.DROPPED, Optional.ofNullable(promoted));
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(capacity, List.copyOf(enrolled), List.copyOf(waitlisted));
    }

    private static boolean isInvalidId(String learnerId) {
        return learnerId == null || learnerId.isBlank() || !learnerId.equals(learnerId.strip());
    }
}
