package campus.patterns.strategy;

import campus.model.Role;
import campus.model.User;
import java.util.List;

public interface ApprovalStrategy {
    String SAFETY = "SAFETY";
    String ADMIN = "ADMIN";

    String name();

    List<String> requiredSteps(User requester);

    class Immediate implements ApprovalStrategy {
        public String name() {
            return "Instant confirmation";
        }

        public List<String> requiredSteps(User requester) {
            return List.of();
        }
    }

    class AdminApproval implements ApprovalStrategy {
        public String name() {
            return "Admin approval for students and TAs";
        }

        public List<String> requiredSteps(User requester) {
            boolean needsApproval = requester.role == Role.STUDENT || requester.role == Role.TA;
            return needsApproval ? List.of(ADMIN) : List.of();
        }
    }

    class SafetyReview implements ApprovalStrategy {
        public String name() {
            return "Safety review before confirmation";
        }

        public List<String> requiredSteps(User requester) {
            return switch (requester.role) {
                case ADMIN -> List.of();
                case FACULTY -> List.of(SAFETY);
                default -> List.of(SAFETY, ADMIN);
            };
        }
    }
}
