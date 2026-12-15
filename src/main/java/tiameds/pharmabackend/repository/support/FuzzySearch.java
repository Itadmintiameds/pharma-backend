package tiameds.pharmabackend.repository.support;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Locale;

/**
 * Search that ignores case, spaces and punctuation on both sides: the typed
 * term and the stored value are reduced to their letters and digits before a
 * "contains" match. So "sv" finds "S V Set", "s.v set" and "SV-SET", "9845 12"
 * finds "984512...", and "svset" finds "S V Set".
 *
 * Runs in PostgreSQL (regexp_replace), so it can be combined with paging.
 */
public final class FuzzySearch {

    // Everything that is not a letter or digit, in PostgreSQL regex syntax.
    private static final String NON_ALNUM_SQL = "[^[:alnum:]]";

    private FuzzySearch() {
    }


    /**
     * The term reduced to lower-case letters and digits; empty when the term
     * is missing or has none (e.g. "  - "), meaning "no search filter".
     */
    public static String normalize(String term) {

        if (term == null) {
            return "";
        }

        return term.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }


    /**
     * True when any of the columns contains the normalized term. The term must
     * come from {@link #normalize}, so it holds no LIKE wildcards to escape.
     */
    @SafeVarargs
    public static Predicate anyContains(
            CriteriaBuilder cb,
            String normalizedTerm,
            Expression<String>... columns) {

        String pattern = "%" + normalizedTerm + "%";

        Predicate[] matches = new Predicate[columns.length];

        for (int i = 0; i < columns.length; i++) {
            matches[i] = cb.like(normalized(cb, columns[i]), pattern);
        }

        return cb.or(matches);
    }


    /**
     * True when the column, reduced the same way, equals the normalized value.
     * Used for free-text category columns, so "Damaged – Inter-Store Transfer"
     * matches "damaged - inter store transfer" whatever the dash or spacing.
     */
    public static Predicate equalsNormalized(
            CriteriaBuilder cb,
            String normalizedValue,
            Expression<String> column) {

        return cb.equal(normalized(cb, column), normalizedValue);
    }


    private static Expression<String> normalized(CriteriaBuilder cb, Expression<String> column) {

        return cb.function(
                "regexp_replace",
                String.class,
                cb.lower(column),
                cb.literal(NON_ALNUM_SQL),
                cb.literal(""),
                cb.literal("g"));
    }
}
