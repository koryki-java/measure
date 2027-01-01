# Changelog

All notable changes to this project are documented here.

## [Unreleased]

## [0.6.0] - 2027-01-01

Needs `koryki-core` 0.6.0.

### Added

- **Measures that do not belong to each other are each calculated over their own table.** Sales and returns that a
  query links only through the product used to be joined, so revenue counted only products that were also returned,
  **without an error**. The links of the query show it: many rows of the one and many of the other for one product. A
  sale and its store, or a return linked to its sale, stay as they were. `shared()` gives the old result.
  `Rewritten.ownTables()` names those measures and the conditions that do not reach each of them.
- **A plain aggregate next to `agg()`**: `FETCH d.year, agg(ss.tickets), count_distinct(ss.customer_sk)`, also
  in one expression with a measure and in the `FILTER`. It works where the query needs no layers and is refused
  elsewhere, as before.
- `ASC_NULLS_FIRST` and `DESC_NULLS_FIRST` of core are kept in the rewritten query.

### Fixed

- **An `EXISTS` is read as a filter of the table it starts from.** What it links itself counted as a reference to the
  query around it.
- **A word in a string or a comment is no longer taken for a name.** `FILTER e.job <> 'aggr'` was refused as a use of a
  reserved name, and `agg /* ... */ (e.sum_sal)` was not seen as a call. The rewriter reads the tokens of the query now,
  not its text.
- **Symmetric relations take the plain form.** A relation marked `symmetric` was never recognised as leading to one
  row, so on a catalog that marks its relations that way every query with a link was written with layers. The rows
  were right, the SQL was longer and slower than needed.

### Changed

- **Renamed to `measure`, incompatibly:** the artifact is now `ai.koryki.measure:koryki-measure`
  (was `ai.koryki.measures:koryki-measures`), the repository `koryki-java/measure`, the subproject
  `measure`. The Java packages (`ai.koryki.measure`) and the module name were already singular and
  stay. Update the dependency coordinates; no code change is needed. 0.5.0 stays on Maven Central
  under the old coordinates and gets no further releases there.

## [0.5.0] - 2026-12-05

The first release. Named aggregates of the tables of a koryki catalog, and a rewriter that turns KQL
with `agg()` into plain KQL.

### Added

- **The measure catalog** (`ai.koryki.measure.catalog`, `MeasureCatalogLoader`): a JSON file beside the
  koryki catalog, a list of tables with their qualifiers, the measures of each, and the directions
  in which a filter travels along a relation. `MeasureCheck` checks it against a `Schema` when it is
  read and refuses a measure whose table is gone, naming it. A measure can join other tables, and a
  derived measure is an expression over other measures.
- **`AggRewriter`** (`ai.koryki.measure.generator`): KQL with `agg(alias.measure)` in, KQL out, built
  on koryki-core. Each measure counts the rows of its own table once, however the query joins or
  filters.
  - the plain form where no join can repeat the rows of the measure's table, and the layered form
    (`WITH` blocks, a distinct domain per table, one aggregate per layer, a `UNIONALL` of padded
    branches and a final merge) where one can; the identity of a row is its primary key, else a unique
    key over `NOT NULL` columns, and a table without one is read in the plain form;
  - optional (`+`) and `FULL` links, `ROLLUP`, `HAVING`, ordering and limit, `WITH` blocks, scalar
    and correlated sub-queries, set operations, windowed aggregates over `agg()`;
  - a group a layer has no rows for is padded: with a typed NULL in the shared domain, with the measure
    over no rows in a rooted one. Neither depends on the name of the aggregate function;
  - `rooted()`: an opt-in domain of its own for every measure, starting at the measure's table, where a
    filter reaches a measure only along a relation whose direction allows it (`BOTH`, `FROM_TO`,
    `TO_FROM`, `NONE`), after Apache Ossie's `filter_direction`.
- **`MeasureQueryRewriter`**, **`Rewritten`** and **`SourceMap`**: the rewritten query with the
  provenance of every result column (which measure, which expression as written) and a map from
  rewritten ranges back to the user's query. A trailing `VISUALIZE` clause is kept out of the rewrite.
- **Refusals instead of wrong answers.** What the rewriter cannot do correctly it refuses, with a
  range in the user's query and the reason: a plain aggregate next to `agg()`, reserved block names,
  `FETCH DISTINCT` with `ROLLUP`, a measure column of a block used as a value, among others. See
  [REWRITE.md](docs/REWRITE.md).
- **Tests against shared corpora:** the Northwind measures corpus (24 queries, rewritten KQL, rows,
  provenance and refusals as goldens), the TPC-DS corpus, the SCOTT corpus, and the query cases and
  discussions of Apache Ossie. The Northwind corpus ran on SQL Server, Snowflake, PostgreSQL, MariaDB,
  Oracle, Trino, SQLite and DuckDB, with the rows of the DuckDB golden (2026-12-05).
- **`./gradlew verify`**: runs every suite anew and writes `docs/verification/<version>.md`, the commit,
  the pinned versions, the corpus commits and the counts. See [VERIFICATION.md](docs/VERIFICATION.md).
- **Release plumbing:** signed publication to Maven Central from GitHub Actions, a CycloneDX SBOM next
  to the jar, a secret scan, and a reproducible jar manifest.

### Requires

- `koryki-core` 0.5.1 or later: the rewriter uses core's identity rules (unique keys over `NOT NULL`
  columns) and its type derivation for the typed NULL of the shared domain.
