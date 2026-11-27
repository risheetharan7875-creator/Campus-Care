package campuscare.model;

/**
 * Stored advisory AI output for one feature invocation.
 */
public class AIAnalysis {

    private final String analysisId;
    private final String issueId;
    private final String requestedBy;
    private final String feature;
    private final String prompt;
    private final String reply;
    private final String createdAt;
    private final boolean aiAvailable;

    /**
     * Creates an AI analysis record.
     *
     * @param analysisId unique analysis ID
     * @param issueId linked issue ID, or empty for campus-wide analysis
     * @param requestedBy requesting user ID
     * @param feature AI feature name
     * @param prompt bounded prompt sent to the provider
     * @param reply returned reply or fallback text
     * @param createdAt creation timestamp
     * @param aiAvailable true when the provider replied successfully
     */
    public AIAnalysis(String analysisId, String issueId, String requestedBy, String feature,
            String prompt, String reply, String createdAt, boolean aiAvailable) {
        this.analysisId = analysisId;
        this.issueId = issueId;
        this.requestedBy = requestedBy;
        this.feature = feature;
        this.prompt = prompt;
        this.reply = reply;
        this.createdAt = createdAt;
        this.aiAvailable = aiAvailable;
    }

    /** @return unique analysis ID */
    public String getAnalysisId() {
        return analysisId;
    }

    /** @return linked issue ID, or empty */
    public String getIssueId() {
        return issueId;
    }

    /** @return requesting user ID */
    public String getRequestedBy() {
        return requestedBy;
    }

    /** @return AI feature name */
    public String getFeature() {
        return feature;
    }

    /** @return stored prompt */
    public String getPrompt() {
        return prompt;
    }

    /** @return stored reply or fallback text */
    public String getReply() {
        return reply;
    }

    /** @return creation timestamp */
    public String getCreatedAt() {
        return createdAt;
    }

    /** @return true when the provider replied successfully */
    public boolean isAiAvailable() {
        return aiAvailable;
    }
}
