import java.util.Set;

public class Demo {
    public static void main(String[] args) {
        Set<String> prerequisiteCompleted = Set.of("asha", "ben", "chris");
        CourseWaitlist course = new CourseWaitlist(1, prerequisiteCompleted::contains);

        System.out.println(course.enroll("asha"));
        System.out.println(course.enroll("ben"));
        System.out.println(course.enroll("chris"));
        System.out.println(course.drop("asha"));
        System.out.println(course.snapshot());
    }
}
