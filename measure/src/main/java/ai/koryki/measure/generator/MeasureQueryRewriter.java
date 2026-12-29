package ai.koryki.measure.generator;

import ai.koryki.iql.LinkResolver;
import ai.koryki.iql.validate.ValidateException;
import ai.koryki.iql.validate.Violation;
import ai.koryki.kql.QueryRewriter;
import ai.koryki.measure.catalog.MeasureCatalog;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The measures as a {@link QueryRewriter}: attach it to the resolver of a catalog ({@code
 * resolver.queryRewriter(new MeasureQueryRewriter(rewriter))}) and every way into the transpiler
 * reads {@code agg(alias.measure)}, with the ranges of violations and exceptions in the query that
 * was asked.
 *
 * <p>A query the rewriter refuses raises a {@link ValidateException} whose violations carry the
 * range of their cause in the user's query.
 */
public final class MeasureQueryRewriter implements QueryRewriter {

    /** The category of a violation that is the rewriter's refusal. */
    public static final String CATEGORY = "measure";

    private final AggRewriter rewriter;

    public MeasureQueryRewriter(AggRewriter rewriter) {
        this.rewriter = rewriter;
    }

    /**
     * The resolvers of a catalog with measures: each reads {@code agg(alias.measure)}, so that
     * everything built on the resolver accepts it. One resolver for each language, made when it is
     * asked for.
     */
    public static Function<Locale, LinkResolver> resolvers(
            Function<Locale, LinkResolver> plain, MeasureCatalog measures) {
        Map<Locale, LinkResolver> byLocale = new ConcurrentHashMap<>();
        return locale ->
                byLocale.computeIfAbsent(
                        locale,
                        l -> {
                            LinkResolver r = plain.apply(l);
                            return r.queryRewriter(
                                    new MeasureQueryRewriter(
                                            new AggRewriter(
                                                    r.getSchema(), r.getModel(), measures)));
                        });
    }

    @Override
    public Rewrite rewrite(String kql) {
        Rewritten rewritten = rewriter.rewrite(kql);
        if (!rewritten.ok()) {
            throw new ValidateException(
                    rewritten.problems().stream()
                            .map(p -> new Violation(CATEGORY, "agg", p.range(), p.text()))
                            .toList());
        }
        if (rewritten.map() == null || rewritten.kql().equals(kql)) {
            // no agg(...) read a measure: it was in a comment or a string
            return Rewrite.unchanged(kql);
        }
        return new Rewrite(rewritten.kql(), rewritten.map()::toOriginal);
    }
}
