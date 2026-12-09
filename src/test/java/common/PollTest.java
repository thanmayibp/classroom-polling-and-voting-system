package common;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PollTest {
    @Test
    void recordsOneVotePerStudent() {
        Poll poll = new Poll("poll-1", "Favorite language?",
                Arrays.asList("Java", "Python"));

        assertEquals(Poll.VoteResult.ACCEPTED,
                poll.recordVote("  Alice  ", 0));
        assertEquals(Poll.VoteResult.DUPLICATE_STUDENT,
                poll.recordVote("alice", 1));
        assertEquals(1, poll.getVoteCount(0));
        assertEquals(0, poll.getVoteCount(1));
        assertEquals(1, poll.getTotalVotes());
    }

    @Test
    void rejectsAnInvalidOption() {
        Poll poll = new Poll("poll-1", "Question",
                Arrays.asList("Yes", "No"));

        assertEquals(Poll.VoteResult.INVALID_OPTION,
                poll.recordVote("Student", 2));
        assertEquals(0, poll.getTotalVotes());
    }
}
