package common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Stores one poll and its votes. Synchronized vote methods keep counts
 * consistent when several client-handler threads submit votes at once.
 */
public class Poll {
    public enum VoteResult {
        ACCEPTED,
        DUPLICATE_STUDENT,
        INVALID_STUDENT,
        INVALID_OPTION
    }

    private final String id;
    private final String question;
    private final List<String> options;
    private final int[] voteCounts;
    private final Set<String> voters;

    public Poll(String id, String question, List<String> options) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("A poll ID is required.");
        }
        if (question == null || question.trim().isEmpty()) {
            throw new IllegalArgumentException("A poll question is required.");
        }
        if (options == null || options.size() < 2) {
            throw new IllegalArgumentException("A poll needs at least two options.");
        }

        List<String> checkedOptions = new ArrayList<String>();
        for (String option : options) {
            if (option == null || option.trim().isEmpty()) {
                throw new IllegalArgumentException("Poll options cannot be empty.");
            }
            checkedOptions.add(option.trim());
        }

        this.id = id.trim();
        this.question = question.trim();
        // Keep the option list private and unchangeable after construction.
        this.options = Collections.unmodifiableList(checkedOptions);
        this.voteCounts = new int[checkedOptions.size()];
        this.voters = new HashSet<String>();
    }

    public String getId() {
        return id;
    }

    public String getQuestion() {
        return question;
    }

    public List<String> getOptions() {
        return options;
    }

    /**
     * Records one vote, or returns why it could not be recorded.
     * Student names are compared without case sensitivity or surrounding spaces.
     */
    public synchronized VoteResult recordVote(String studentName, int optionIndex) {
        if (studentName == null || studentName.trim().isEmpty()) {
            return VoteResult.INVALID_STUDENT;
        }
        if (optionIndex < 0 || optionIndex >= options.size()) {
            return VoteResult.INVALID_OPTION;
        }

        String voterKey = studentName.trim().toLowerCase(Locale.ROOT);
        if (!voters.add(voterKey)) {
            return VoteResult.DUPLICATE_STUDENT;
        }

        voteCounts[optionIndex]++;
        return VoteResult.ACCEPTED;
    }

    public synchronized int getVoteCount(int optionIndex) {
        checkOptionIndex(optionIndex);
        return voteCounts[optionIndex];
    }

    public synchronized int getTotalVotes() {
        int total = 0;
        for (int count : voteCounts) {
            total += count;
        }
        return total;
    }

    public synchronized double getPercentage(int optionIndex) {
        checkOptionIndex(optionIndex);
        int totalVotes = getTotalVotes();
        if (totalVotes == 0) {
            return 0.0;
        }
        return voteCounts[optionIndex] * 100.0 / totalVotes;
    }

    /**
     * Returns a read-only snapshot so callers cannot change the poll's counts.
     */
    public synchronized List<Integer> getVoteCounts() {
        List<Integer> counts = new ArrayList<Integer>();
        for (int count : voteCounts) {
            counts.add(count);
        }
        return Collections.unmodifiableList(counts);
    }

    private void checkOptionIndex(int optionIndex) {
        if (optionIndex < 0 || optionIndex >= options.size()) {
            throw new IllegalArgumentException("Option index is out of range.");
        }
    }
}
