package campus.patterns.chain;

import campus.model.BookingException;
import campus.model.Reservation;
import campus.model.Role;
import campus.model.User;
import campus.patterns.strategy.ApprovalStrategy;

public abstract class ApprovalChain {
    public abstract static class ApprovalHandler {
        private ApprovalHandler next;

        public ApprovalHandler then(ApprovalHandler handler) {
            this.next = handler;
            return handler;
        }

        public final String handle(Reservation r, User approver, boolean approve) {
            String step = r.steps.peek();
            if (step == null) {
                throw new BookingException("Nothing to approve");
            }
            if (step.equals(stepName())) {
                if (!canDecide(approver)) {
                    throw new BookingException("You are not allowed to decide the " + step + " step");
                }
                if (approve) {
                    r.approve();
                    return step + " step approved by " + approver.name;
                }
                r.reject();
                return step + " step rejected by " + approver.name;
            }
            if (next == null) {
                throw new BookingException("No handler for step " + step);
            }
            return next.handle(r, approver, approve);
        }

        public boolean canHandleNow(Reservation r, User approver) {
            String step = r.steps.peek();
            if (step == null) {
                return false;
            }
            if (step.equals(stepName())) {
                return canDecide(approver);
            }
            return next != null && next.canHandleNow(r, approver);
        }

        protected abstract String stepName();

        protected abstract boolean canDecide(User approver);
    }

    public static class SafetyReviewHandler extends ApprovalHandler {
        protected String stepName() { return ApprovalStrategy.SAFETY; }
        protected boolean canDecide(User u) { return u.safetyOfficer || u.role == Role.ADMIN; }
    }

    public static class AdminHandler extends ApprovalHandler {
        protected String stepName() { return ApprovalStrategy.ADMIN; }
        protected boolean canDecide(User u) { return u.role == Role.ADMIN; }
    }

    public static ApprovalHandler standard() {
        ApprovalHandler first = new SafetyReviewHandler();
        first.then(new AdminHandler());
        return first;
    }
}
