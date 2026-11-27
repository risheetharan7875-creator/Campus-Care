package campuscare.model;

/**
 * Student feedback submitted after an issue is resolved.
 */
public class Feedback {

    private final String feedbackId;
    private final String issueId;
    private final String studentId;
    private final String submittedAt;
    private int rating;
    private String comment;

    /**
     * Creates a feedback record.
     *
     * @param feedbackId unique feedback ID
     * @param issueId linked issue ID
     * @param studentId submitting student ID
     * @param rating rating from 1 to 5
     * @param comment optional comment
     * @param submittedAt submission timestamp
     */
    public Feedback(String feedbackId, String issueId, String studentId, int rating,
            String comment, String submittedAt) {
        this.feedbackId = feedbackId;
        this.issueId = issueId;
        this.studentId = studentId;
        this.rating = rating;
        this.comment = comment;
        this.submittedAt = submittedAt;
    }

    /** @return unique feedback ID */
    public String getFeedbackId() {
        return feedbackId;
    }

    /** @return linked issue ID */
    public String getIssueId() {
        return issueId;
    }

    /** @return submitting student ID */
    public String getStudentId() {
        return studentId;
    }

    /** @return rating from 1 to 5 */
    public int getRating() {
        return rating;
    }

    /** @param rating new rating */
    public void setRating(int rating) {
        this.rating = rating;
    }

    /** @return optional comment */
    public String getComment() {
        return comment;
    }

    /** @param comment new comment */
    public void setComment(String comment) {
        this.comment = comment;
    }

    /** @return submission timestamp */
    public String getSubmittedAt() {
        return submittedAt;
    }
}
