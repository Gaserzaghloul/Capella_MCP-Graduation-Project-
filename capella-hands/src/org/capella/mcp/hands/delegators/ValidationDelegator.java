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

    public String validateModel(String layer) {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return errorJson("No active session.");

            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
            IBatchValidator validator = ModelValidationService.getInstance().newValidator(EvaluationMode.BATCH);
            validator.setIncludeLiveConstraints(true);

            IStatus status;
            if (layer == null || layer.isEmpty() || "WHOLE".equalsIgnoreCase(layer)) {
                // ARCADIA Focus: Validate ONLY System Analysis, Logical Architecture, and Physical Architecture.
                // This explicitly skips Operational Analysis (OA) and End-Product Breakdown Structure (EPBS).
                org.eclipse.core.runtime.MultiStatus multi = new org.eclipse.core.runtime.MultiStatus(
                        "org.capella.mcp.hands", 0, "ARCADIA Layer Validation (SA/LA/PA)", null);
                
                EObject sa = ModelHelper.findSystemAnalysis(project);
                if (sa != null) multi.add(validator.validate(sa));
                
                EObject la = ModelHelper.findLogicalArchitecture(project);
                if (la != null) multi.add(validator.validate(la));
                
                EObject pa = ModelHelper.findPhysicalArchitecture(project);
                if (pa != null) multi.add(validator.validate(pa));
                
                status = multi;
            } else if ("SA".equalsIgnoreCase(layer)) {
                EObject sa = ModelHelper.findSystemAnalysis(project);
                if (sa == null) return errorJson("System Analysis layer not found.");
                status = validator.validate(sa);
            } else if ("LA".equalsIgnoreCase(layer)) {
                EObject la = ModelHelper.findLogicalArchitecture(project);
                if (la == null) return errorJson("Logical Architecture layer not found.");
                status = validator.validate(la);
            } else if ("PA".equalsIgnoreCase(layer)) {
                EObject pa = ModelHelper.findPhysicalArchitecture(project);
                if (pa == null) return errorJson("Physical Architecture layer not found.");
                status = validator.validate(pa);
            } else {
                return errorJson("Unknown layer: " + layer + ". Use SA, LA, PA, or WHOLE.");
            }

            if (status.isOK()) {
                // Double check if there are any issues that were suppressed by our logic
                int totalCount = countTotalIssues(status);
                if (totalCount == 0) {
                    return "{\"status\":\"OK\",\"total\":0,\"errors\":0,\"warnings\":0,\"issues\":[]}";
                }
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

    private boolean shouldIgnore(IStatus status) {
        String msg = status.getMessage();
        if (msg == null || msg.isEmpty()) return true;
        // Skip Operational Analysis noise (OA layer)
        if (msg.contains("(Operational Entity)") || msg.contains("Operational Activity") || msg.contains("Operational Process")) return true;
        // Skip EPBS noise (Configuration Items)
        if (msg.contains("Configuration Item")) return true;
        return false;
    }

    private void collectIssues(IStatus status, List<Issue> issues, int limit) {
        if (issues.size() >= limit) return;

        if (!status.isMultiStatus()
                && (status.getSeverity() == IStatus.ERROR || status.getSeverity() == IStatus.WARNING)) {
            
            if (shouldIgnore(status)) return;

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
        if (status.getSeverity() == IStatus.ERROR || status.getSeverity() == IStatus.WARNING) {
            return shouldIgnore(status) ? 0 : 1;
        }
        return 0;
    }
}
