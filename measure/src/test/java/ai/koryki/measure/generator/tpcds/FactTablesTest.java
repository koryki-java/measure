/*
 * Copyright 2025-2026 Johannes Zemlin
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package ai.koryki.measure.generator.tpcds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.koryki.catalog.CatalogLoader;
import ai.koryki.catalog.domain.Model;
import ai.koryki.catalog.schema.Schema;
import ai.koryki.databases.cases.CSVAssert;
import ai.koryki.databases.cases.ListWithSqlResult;
import ai.koryki.databases.cases.StableFormat;
import ai.koryki.duckdb.DuckdbDatabase;
import ai.koryki.duckdb.SqlQueryRenderer;
import ai.koryki.iql.LinkResolver;
import ai.koryki.kql.Engine;
import ai.koryki.kql.EngineBuilder;
import ai.koryki.kql.HeaderInfo;
import ai.koryki.measure.MeasureCatalogLoader;
import ai.koryki.measure.MeasureCopy;
import ai.koryki.measure.catalog.MeasureCatalog;
import ai.koryki.measure.generator.AggRewriter;
import ai.koryki.measure.generator.Rewritten;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * Measures of two fact tables in one select: each is evaluated over its own table. The truth is
 * always a query of one fact table, so nothing here compares the rewriter with itself.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FactTablesTest {

    private static final String CATALOG = "/ai/koryki/duckdb/databases/tpcds";
    private static final Pattern FIELD = Pattern.compile("\"((?:[^\"]|\"\")*)\"");
    private static final String FETCH =
            " FETCH i.category category ASC, agg(ss.revenue) revenue, agg(sr.refunded) refunded";
    private static final String BOTH =
            "FIND item i, i VIA same_item store_sales ss, i VIA same_item store_returns sr";
    private static final String THROUGH_SALE =
            "FIND store_sales ss, ss VIA same_item item i, ss VIA same_sale store_returns sr"
                    + FETCH;
    private static final String REVENUE =
            "FIND store_sales ss, ss VIA same_item item i"
                    + " FETCH i.category category ASC, agg(ss.revenue) revenue";
    private static final String REFUNDED =
            "FIND store_returns sr, sr VIA same_item item i"
                    + " FETCH i.category category ASC, agg(sr.refunded) refunded";

    // of its own: the test does not depend on what the released catalog has
    private static final String MEASURES =
            """
            { "tables": [
              { "table": "store_sales", "measures": [
                { "name": "revenue", "expression": "sum(ss_net_paid)" },
                { "name": "total_profit", "expression": "sum(ss_net_profit)" } ] },
              { "table": "store_returns", "measures": [
                { "name": "refunded", "expression": "sum(sr_return_amt)" } ] },
              { "table": "store", "measures": [
                { "name": "total_employees", "expression": "sum(s_number_employees)" } ] } ] }
            """;

    private AggRewriter plain; // no table is marked
    private AggRewriter marked;
    private Engine<HeaderInfo, ListWithSqlResult<HeaderInfo>> engine;

    @BeforeAll
    void setup() throws IOException {
        Schema schema = CatalogLoader.db(CATALOG);
        Model model = CatalogLoader.model(CATALOG + "/model", Locale.ENGLISH);
        MeasureCatalog unmarked = MeasureCatalogLoader.read(MEASURES, schema);
        plain = new AggRewriter(schema, model, unmarked);
        MeasureCatalog facts = MeasureCopy.deepCopy(unmarked);
        facts.getTables().stream()
                .filter(t -> !t.getTable().equals("store"))
                .forEach(t -> t.setFact(true));
        // through the copy and the file format, so the mark is read as it is written
        marked =
                new AggRewriter(
                        schema,
                        model,
                        MeasureCatalogLoader.read(
                                MeasureCatalogLoader.toJson(MeasureCopy.deepCopy(facts)), schema));
        Path file = Files.createTempFile("tpcds-", ".duckdb");
        file.toFile().deleteOnExit();
        engine =
                EngineBuilder.headers(
                                new DuckdbDatabase<ListWithSqlResult<HeaderInfo>>(
                                        "tpcds",
                                        DuckdbDatabase.fromResource(
                                                CATALOG + "/tpcds.duckdb", file),
                                        ZoneId.of("UTC")),
                                new LinkResolver(Locale.ENGLISH, schema, model, true),
                                () -> new SqlQueryRenderer(ZoneId.of("UTC")))
                        .valueFormat(new StableFormat(Locale.ROOT))
                        .build();
    }

    private List<List<String>> rows(AggRewriter rewriter, String kql) {
        Rewritten r = rewriter.rewrite(kql);
        assertTrue(r.ok(), () -> r.violations().toString());
        String[] lines = new CSVAssert<>(engine, r.kql(), "facts").getCsv().split("\\R");
        List<List<String>> rows = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            Matcher m = FIELD.matcher(lines[i]);
            List<String> cells = new ArrayList<>();
            while (m.find()) {
                cells.add(m.group(1));
            }
            rows.add(cells);
        }
        rows.sort(Comparator.comparing(Object::toString));
        return rows;
    }

    /** Column {@code c} of a result, beside the first. */
    private static List<List<String>> with(List<List<String>> rows, int c) {
        return rows.stream().map(r -> List.of(r.get(0), r.get(c))).toList();
    }

    private void bothAreWhole(String kql) {
        List<List<String>> rows = rows(marked, kql);
        assertEquals(rows(plain, REVENUE), with(rows, 1));
        assertEquals(rows(plain, REFUNDED), with(rows, 2));
    }

    private void staysAsItWas(String kql) {
        assertTrue(plain.rewrite(kql).ok(), () -> plain.rewrite(kql).violations().toString());
        assertEquals(plain.rewrite(kql).kql(), marked.rewrite(kql).kql());
        assertTrue(marked.rewrite(kql).ownTables().isEmpty());
    }

    @Test
    void eachFactTableIsReadWhole() {
        bothAreWhole(BOTH + FETCH);
        assertEquals(2, marked.rewrite(BOTH + FETCH).ownTables().size());
        assertTrue(plain.rewrite(BOTH + FETCH).ownTables().isEmpty());
    }

    @Test
    void aSaleLinkedToItsReturnStaysAsItWas() {
        // only what was returned counts, which may well be what was asked
        staysAsItWas(THROUGH_SALE);
    }

    @Test
    void anOptionalLinkToTheSharedTableMakesNoDifference() {
        bothAreWhole(
                "FIND item i, i VIA same_item + store_sales ss, i VIA same_item + store_returns sr"
                        + FETCH);
    }

    @Test
    void aFilterRestrictsTheFactTableItIsLinkedTo() {
        String sold =
                "FIND store_sales ss, ss VIA same_item item i, ss VIA same_sold_date date_dim d";
        String kql = BOTH + ", ss VIA same_sold_date date_dim d FILTER d.year = 2001" + FETCH;
        List<List<String>> rows = rows(marked, kql);
        assertEquals(
                rows(
                        plain,
                        sold
                                + " FILTER d.year = 2001"
                                + " FETCH i.category category ASC, agg(ss.revenue) revenue"),
                with(rows, 1));
        assertEquals(rows(plain, REFUNDED), with(rows, 2));
        // and the rewriter says which figure the condition does not touch
        assertEquals(
                List.of(
                        new Rewritten.OwnTable("store_sales.revenue", List.of()),
                        new Rewritten.OwnTable("store_returns.refunded", List.of("d.year = 2001"))),
                marked.rewrite(kql).ownTables());
    }

    @Test
    void aFilterOnTheSharedTableRestrictsBoth() {
        String only = " FILTER i.category = 'Books'";
        List<List<String>> rows = rows(marked, BOTH + only + FETCH);
        assertEquals(1, rows.size());
        assertEquals(
                rows(plain, REVENUE).stream().filter(r -> r.get(0).equals("Books")).toList(),
                with(rows, 1));
        assertEquals(
                rows(plain, REFUNDED).stream().filter(r -> r.get(0).equals("Books")).toList(),
                with(rows, 2));
    }

    @Test
    void aSelectInABlockIsDecidedOnItsOwn() {
        String kql =
                "WITH b AS ("
                        + BOTH
                        + " FETCH i.category category, agg(ss.revenue) revenue, agg(sr.refunded) refunded)"
                        + " FIND b x FETCH x.category category ASC, x.revenue revenue, x.refunded refunded";
        bothAreWhole(kql);
        assertEquals(2, marked.rewrite(kql).ownTables().size());
    }

    @Test
    void oneFactTableStaysAsItWas() {
        // the profit of what was returned: the link to the returns is the restriction meant
        staysAsItWas(
                "FIND store_returns sr, sr VIA same_sale store_sales ss, ss VIA same_item item i"
                        + " FETCH i.category category ASC, agg(ss.total_profit) profit");
    }

    @Test
    void aMeasureOfADimensionStaysAsItWas() {
        // the employees of the stores that sold something, not of all stores
        staysAsItWas(
                "FIND store s, s VIA same_store store_sales ss"
                        + " FETCH s.state state ASC, agg(s.total_employees) employees,"
                        + " agg(ss.revenue) revenue");
    }

    @Test
    void aGroupOneTableCannotReachStaysAsItWas() {
        // the store of the sale says nothing about a return that is linked by the product only
        staysAsItWas(
                BOTH
                        + ", ss VIA same_store store s"
                        + " FETCH s.state state ASC, agg(ss.revenue) revenue, agg(sr.refunded) refunded");
    }

    @Test
    void sharedIgnoresTheMark() {
        assertTrue(plain.rewrite(BOTH + FETCH).ok());
        assertEquals(
                plain.rewrite(BOTH + FETCH).kql(), marked.shared().rewrite(BOTH + FETCH).kql());
    }
}
