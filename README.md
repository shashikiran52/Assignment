# Course waitlist

This Java service implements enrollment, dropping, and FIFO waitlist promotion for one course offering. It uses the assessment's in-memory fallback because no starter project was available.

## Setup and run

Install JDK 21 and run these commands from this directory. The project has no external dependencies.

```sh
mkdir out
javac -Xlint:all -Werror -d out CourseWaitlist.java Demo.java CourseWaitlistTest.java
java -cp out CourseWaitlistTest
java -cp out Demo
```

The test runner reports `PASS: 9 course waitlist tests` on success and exits with an error if a check fails. The demo fills a one-seat offering, queues two learners, and shows the first learner being promoted when the enrolled learner drops.

See [DESIGN.md](DESIGN.md) for the service contract and limitations, and [AI-USE.md](AI-USE.md) for AI contributions and verification evidence.
