
package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.ModelHelper;
import org.capella.mcp.hands.utils.SessionHelper;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.session.Session;
import java.util.ArrayList;
import java.util.List;

/**
 * Headless access to Capella's native validation engine.
 */
public class ValidationDelegator {
    
    public String validateModel() {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";
            
            EObject project = ModelHelper.findProject(session);
            if (project == null) return "ERROR: Capella Project root not found.";
            
            // Try standard EMF Validation Service 
            Object validator = null;
            try {
                Class<?> mvsClass = Class.forName("org.eclipse.emf.validation.service.ModelValidationService");
                Object instance = mvsClass.getMethod("getInstance").invoke(null);
                
                try {
                    // Try newValidator(EvaluationMode)
                    Class<?> evalModeClass = Class.forName("org.eclipse.emf.validation.model.EvaluationMode");
                    Object batchMode = evalModeClass.getField("BATCH").get(null);
                    validator = mvsClass.getMethod("newValidator", evalModeClass).invoke(instance, batchMode);
                } catch (Exception nsme) {
                    return "ERROR: Could not create validator: " + nsme.getMessage();
                }
            } catch (Exception e1) {
                // Try Capella-specific candidate if standard EMF fails
                try {
                    Class<?> cvsClass = Class.forName("org.polarsys.capella.core.validation.CapellaValidationService");
                    validator = cvsClass.getMethod("getInstance").invoke(null);
                } catch (Exception e2) {
                    return "ERROR: No validation service found. Candidates failed: " + e1.getMessage() + ", " + e2.getMessage();
                }
            }
            
            if (validator == null) return "ERROR: Validation service initialized but validator is null.";

            // Run validation
            Class<?> validatorClass = validator.getClass();
            IStatus status = null;
            try {
                // Most validators have a validate(EObject) method
                status = (IStatus) validatorClass.getMethod("validate", EObject.class).invoke(validator, project);
            } catch (Exception e3) {
                return "ERROR: Validator found (" + validatorClass.getName() + ") but validate() call failed: " + e3.getMessage();
            }
            
            if (status == null) return "ERROR: Validation returned null status.";
            
            if (status.isOK()) {
                return "SUCCESS: Model is valid. No issues found.";
            }
            
            // Collect issues (limit to top 15 to avoid LLM context overflow)
            List<String> issues = new ArrayList<>();
            collectIssues(status, issues, 15);
            
            String summary = String.format("VALIDATION COMPLETED: Found %d issues. Top results: \n- %s", 
                countTotalIssues(status), String.join("\n- ", issues));
                
            return summary;
            
        } catch (Exception e) {
            return "ERROR: Could not execute validation: " + e.getMessage();
        }
    }
    
    private void collectIssues(IStatus status, List<String> issues, int limit) {
        if (issues.size() >= limit) return;
        
        if (status.getSeverity() == IStatus.ERROR || status.getSeverity() == IStatus.WARNING) {
            if (status.getMessage() != null && !status.getMessage().isEmpty() && !status.isMultiStatus()) {
                String sev = (status.getSeverity() == IStatus.ERROR) ? "[ERROR]" : "[WARN]";
                issues.add(sev + " " + status.getMessage());
            }
        }
        
        for (IStatus child : status.getChildren()) {
            collectIssues(child, issues, limit);
        }
    }
    
    private int countTotalIssues(IStatus status) {
        int count = (status.isMultiStatus() || status.getMessage() == null) ? 0 : 1;
        for (IStatus child : status.getChildren()) {
            count += countTotalIssues(child);
        }
        return count;
    }
}
