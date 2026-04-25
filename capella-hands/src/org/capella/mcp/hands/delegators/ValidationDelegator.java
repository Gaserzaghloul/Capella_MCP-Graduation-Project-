package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.ModelHelper;
import org.capella.mcp.hands.utils.SessionHelper;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.validation.model.EvaluationMode;
import org.eclipse.emf.validation.service.IBatchValidator;
import org.eclipse.emf.validation.service.ModelValidationService;
import org.eclipse.sirius.business.api.session.Session;

import java.util.ArrayList;
import java.util.List;

/**
 * Headless access to Capella's native EMF validation engine.
 * Returns structured JSON so the Validation Dashboard can parse it directly.
 * Requires: org.eclipse.emf.validation in MANIFEST.MF Require-Bundle.
 */
public class ValidationDelegator {

    private static class Issue {
        final String severity; // "ERROR" or "WARN"
        final String message;
        Issue(String severity, String message) {
            this.severity = severity;
            this.message  = message;
        }
    }

    public String validateModel() {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return errorJson("No active session.");

            EObject project = ModelHelper.findProject(session);
            if (project == null) return errorJson("Capella Project root not found.");

            IBatchValidator validator = ModelValidationService.getInstance()
                    .newValidator(EvaluationMode.BATCH);
            validator.setIncludeLiveConstraints(true);

            IStatus status = validator.validate(project);

            if (status.isOK()) {
                return "{\"status\":\"OK\",\"total\":0,\"errors\":0,\"warnings\":0,\"issues\":[]}";
            }

            // Collect up to 20 leaf issues
            List<Issue> issues = new ArrayList<>();
            collectIssues(status, issues, 20);

            int errorCount = 0, warnCount = 0;
            for (Issue i : issues) {
                if ("ERROR".equals(i.severity)) errorCount++;
                else warnCount++;
            }
            int totalCount = countTotalIssues(status);

            // Build issues JSON array
            StringBuilder arr = new StringBuilder("[");
            for (int i = 0; i < issues.size(); i++) {
                if (i > 0) arr.append(",");
                arr.append("{\"severity\":\"").append(issues.get(i).severity)
                   .append("\",\"message\":\"").append(escapeJson(issues.get(i).message))
                   .append("\"}");
            }
            arr.append("]");

            return String.format(
                "{\"status\":\"ISSUES_FOUND\",\"total\":%d,\"errors\":%d,\"warnings\":%d,\"issues\":%s}",
                totalCount, errorCount, warnCount, arr
            );

        } catch (Exception e) {
            return errorJson("Validation failed: " + escapeJson(e.getMessage()));
        }
    }

    private String errorJson(String message) {
        return "{\"status\":\"ERROR\",\"total\":0,\"errors\":0,\"warnings\":0,\"message\":\""
                + escapeJson(message) + "\",\"issues\":[]}";
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n");
    }

    private void collectIssues(IStatus status, List<Issue> issues, int limit) {
        if (issues.size() >= limit) return;

        if (!status.isMultiStatus()
                && status.getMessage() != null
                && !status.getMessage().isEmpty()
                && (status.getSeverity() == IStatus.ERROR || status.getSeverity() == IStatus.WARNING)) {
            String sev = (status.getSeverity() == IStatus.ERROR) ? "ERROR" : "WARN";
            issues.add(new Issue(sev, status.getMessage()));
        }

        for (IStatus child : status.getChildren()) {
            collectIssues(child, issues, limit);
        }
    }

    private int countTotalIssues(IStatus status) {
        if (status.isMultiStatus()) {
            int count = 0;
            for (IStatus child : status.getChildren()) count += countTotalIssues(child);
            return count;
        }
        return (status.getSeverity() == IStatus.ERROR || status.getSeverity() == IStatus.WARNING) ? 1 : 0;
    }
}
