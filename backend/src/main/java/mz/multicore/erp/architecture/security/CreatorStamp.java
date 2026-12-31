package mz.multicore.erp.architecture.security;

/**
 * Decides who created a record (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.1): the authenticated user when there is
 * one, {@link #SYSTEM} only for work that runs without a user, such as scheduled jobs and startup tasks.
 */
public final class CreatorStamp {

    public static final String SYSTEM = "SYSTEM";

    private CreatorStamp() {
    }

    /** Creator for the current thread's context. */
    public static String current() {
        return resolve(CurrentUserContext.findCurrentUser());
    }

    /** Creator for the given session; a missing session or a blank username yields {@link #SYSTEM}. */
    public static String resolve(UserSession session) {
        if (session == null || session.username() == null || session.username().isBlank()) {
            return SYSTEM;
        }
        return session.username();
    }

    /** Legacy documents carry no creator, or {@link #SYSTEM}: they belong to nobody in particular. */
    public static boolean hasRealCreator(String creator) {
        return creator != null && !creator.isBlank() && !SYSTEM.equals(creator.trim());
    }

    /** Whether this user created the record, however the username is spelled. */
    static boolean isCreatedBy(String creator, String username) {
        return hasRealCreator(creator) && username != null && creator.trim().equalsIgnoreCase(username.trim());
    }
}
