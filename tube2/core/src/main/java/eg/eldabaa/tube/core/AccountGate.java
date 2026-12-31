package eg.eldabaa.tube.core;

import java.util.Collection;
import java.util.Set;

/** حراس ربط الحساب: التصريح لازم يبقى لنفس الحساب اللي اتختار وبنفس الصلاحية، وصفحات الاشتراكات ما تلفش في حلقة. */
public final class AccountGate {
    private AccountGate() {}
    public static final String SCOPE = "https://www.googleapis.com/auth/youtube.readonly";

    public static boolean identityMatches(String selected, String authorized, Collection<String> granted) {
        return selected != null && !selected.trim().isEmpty() && authorized != null
                && selected.trim().equalsIgnoreCase(authorized.trim()) && granted != null && granted.contains(SCOPE);
    }

    /** pages = رقم الصفحة الجاية (من 1). توكن مكرر أو فاضي أو فوق 500 صفحة = نوقف ونقول إن الاشتراكات ناقصة. */
    public static boolean nextPage(String token, int pages, Set<String> seen) {
        return pages > 0 && pages <= 500 && (token == null || (!token.trim().isEmpty() && seen.add(token)));
    }
}
