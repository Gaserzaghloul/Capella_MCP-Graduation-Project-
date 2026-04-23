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
 * Requires: org.eclipse.emf.validation in MANIFEST.MF Require-Bundle.
 */
public class ValidationDelegator {

    public String validateModel() {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            EObject project = ModelHelper.findProject(session);
            if (project == null) return "ERROR: Capella Project root not found.";

            // Direct API access — no reflection needed now that bundle is declared
            IBatchValidator validator = ModelValidationService.getInstance()
                    .newValidator(EvaluationMode.BATCH);
            validator.setIncludeLiveConstraints(true);

            IStatus status = validator.validate(project);

            if (status.isOK()) {
                return "SUCCESS: Model is valid. No issues found.";
            }

            // Collect issues — cap at 20 to avoid LLM context overflow
            List<String> issues = new ArrayList<>();
            collectIssues(status, issues, 20);
            int total = countTotalIssues(status);

            return String.format(
                "VALIDATION COMPLETE: %d issue(s) found.\n- %s",
                total, String.join("\n- ", issues)
            );

        } catch (Exception e) {
            return "ERROR: Validation failed: " + e.getMessage();
        }
    }

    private void collectIssues(IStatus status, List<String> issues, int limit) {
        if (issues.size() >= limit) return;

        if (!status.isMultiStatus()
                && status.getMessage() != null
                && !status.getMessage().isEmpty()
                && (status.getSeverity() == IStatus.ERROR || status.getSeverity() == IStatus.WARNING)) {
            String sev = (status.getSeverity() == IStatus.ERROR) ? "[ERROR]" : "[WARN]";
            issues.add(sev + " " + status.getMessage());
        }

        for (IStatus child : status.getChildren()) {
            collectIssues(child, issues, limit);
        }
    }

    private int countTotalIssues(IStatus status) {
        if (status.isMultiStatus()) {
            int count = 0;
            for (IStatus child : status.getChildren()) {
                count += countTotalIssues(child);
            }
            return count;
        }
        return (status.getSeverity() == IStatus.ERROR || status.getSeverity() == IStatus.WARNING) ? 1 : 0;
    }
}
