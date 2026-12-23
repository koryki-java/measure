package ai.koryki.measure.generator.tpcds;

import ai.koryki.catalog.CatalogLoader;
import ai.koryki.catalog.domain.Model;
import ai.koryki.catalog.schema.Schema;
import ai.koryki.databases.cases.ListWithSqlResult;
import ai.koryki.databases.cases.StableFormat;
import ai.koryki.duckdb.DuckdbDatabase;
import ai.koryki.duckdb.SqlQueryRenderer;
import ai.koryki.iql.LinkResolver;
import ai.koryki.kql.Engine;
import ai.koryki.kql.EngineBuilder;
import ai.koryki.kql.HeaderInfo;
import ai.koryki.measure.generator.AggRewriter;
import ai.koryki.measure.generator.FixturesTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Locale;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The measures corpus of koryki-java/tpcds, on its DuckDB database (scale factor 0.1). The measures
 * follow the Apache Ossie model {@code tpcds_semantic_model.yaml}.
 */
class AggRewriterFixturesTest extends FixturesTest {

    private static final String CATALOG = "/ai/koryki/duckdb/databases/tpcds";

    private AggRewriter rewriter;
    private Engine<HeaderInfo, ListWithSqlResult<HeaderInfo>> engine;

    @BeforeAll
    void setup() throws IOException {
        Locale locale = Locale.ENGLISH;
        Schema schema = CatalogLoader.db(CATALOG);
        Model model = CatalogLoader.model(CATALOG + "/model", locale);
        rewriter = rewriter(schema, model, measures(getClass(), CATALOG, schema));

        // The database is a resource of the jar: a copy of its own for this process.
        Path file = Files.createTempFile("tpcds-", ".duckdb");
        file.toFile().deleteOnExit();
        var database =
                new DuckdbDatabase<ListWithSqlResult<HeaderInfo>>(
                        "tpcds",
                        DuckdbDatabase.fromResource(CATALOG + "/tpcds.duckdb", file),
                        ZoneId.of("UTC"));
        engine =
                EngineBuilder.headers(
                                database,
                                new LinkResolver(locale, schema, model, true),
                                () -> new SqlQueryRenderer(ZoneId.of("UTC")))
                        .valueFormat(new StableFormat(Locale.ROOT))
                        .build();
    }

    /**
     * The relations of this catalog are symmetric: a query may name the two tables in either order.
     * A sale has one date both ways, so it needs no layers; a store has many sales.
     */
    @Test
    void aSymmetricRelationToOneRowNeedsNoLayers() {
        assertPlainOrLayered(
                "FIND store_sales ss, ss VIA same_sold_date date_dim d"
                        + " FETCH d.year year ASC, agg(ss.total_quantity) x",
                true);
        assertPlainOrLayered(
                "FIND date_dim d, d VIA same_sold_date store_sales ss"
                        + " FETCH d.year year ASC, agg(ss.total_quantity) x",
                true);
        assertPlainOrLayered(
                "FIND store s, s VIA same_store store_sales ss"
                        + " FETCH s.state state ASC, agg(s.total_employees) x",
                false);
    }

    @Test
    void aPlainAggregateStandsNextToAMeasure() {
        String from = "FIND store_sales ss, ss VIA same_sold_date date_dim d\n";
        assertPlainWithTheRowsOf(
                from
                        + "FETCH d.year year ASC, count_distinct(ss.customer_sk) customers,"
                        + " sum(ss.quantity) units",
                from
                        + "FETCH d.year year ASC, count_distinct(ss.customer_sk) customers,"
                        + " agg(ss.total_quantity) units");
    }

    @Override
    protected AggRewriter rewriter() {
        return rewriter;
    }

    @Override
    protected Engine<HeaderInfo, ListWithSqlResult<HeaderInfo>> engine() {
        return engine;
    }
}
