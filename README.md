# koryki measure

Named aggregates of the tables of a [koryki](https://koryki.ai) catalog: the total revenue of `orders`,
defined once, meaning the same in every query.

A measure is **not a column**. It has no value per row and the database does not know it. It is an
unevaluated aggregate; a query that reads it asks for its value in the context of that query, and the
rows it aggregates are the rows of its table, each counted once, however the query joins or filters.
How a measure is evaluated is not part of this project's model class; see [REWRITE.md](docs/REWRITE.md).

## Apache Ossie

`agg()` follows `AGG()` of [Apache Ossie](https://github.com/apache/ossie), as its
[relational query interface](https://github.com/apache/ossie/blob/main/core-spec/relational_semantics.md) defines
it: a measure counts each row of its source once per group, whatever the query joins. The interface is a draft, and
koryki is not a conforming implementation of it:

- The queries are KQL, not SQL, and the rows are identified by the primary key or a unique key of the table.
- Measures that do not belong to each other are each calculated over their own table, where Ossie keeps the join.
- `METRIC()`, a measure defined inside a query, is not implemented: measures are kept in a file.

Queries translated from Ossie's compliance cases are part of the fixtures of
[koryki-java/scott](https://github.com/koryki-java/scott).

## Two parts

| Package | Part |
|---|---|
| `ai.koryki.measure.catalog` | The measure data classes, and nothing else: `Measure`, `MeasureCatalog` (getters and setters, no logic, as core's `catalog.schema`) |
| `ai.koryki.measure` | What is done with them, as core's `catalog` does with its classes: `MeasureCatalogLoader` (read, write), `MeasureCheck` (against a schema), `MeasureCopy`, `Measures` (look up, add) |
| `ai.koryki.measure.generator` | `AggRewriter`: KQL with `agg(alias.measure)` in, plain KQL out, with the columns' provenance. How it works and what it refuses is in [REWRITE.md](docs/REWRITE.md) |


## The file measures.json

```json
{
  "tables": [
    {
      "table": "orders",
      "measures": [
        {
          "name": "revenue",
          "label": "Revenue",
          "expression": "sum(unit_price * quantity)",
          "conceptRef": "money"
        }
      ]
    }
  ]
}
```

Besides the tables the file may say how measures are evaluated: `"domain"` (`shared`, the default, or `rooted`) and
`"relations"`, the direction a filter travels along a relation of the schema (`both`, `from_to`, `to_from`, `none`),
read only by the `rooted` domain. They are checked against the schema with the tables. See *A domain for every
measure* in [REWRITE.md](docs/REWRITE.md).

A query that reads measures of two tables that only meet in a third one (the sales and the returns of a product)
calculates each over its own table; see *Measures that do not belong to each other* in [REWRITE.md](docs/REWRITE.md).

One entry per table. A table with a qualifier of its own (`Table.qualifier` in the catalog) says it with
`"qualifier": ["archive"]` next to `table`, so the same table name in two schemas has measures of its
own. The older form, an object from table name to measures, is still read and never written.

| Field | Description |
|---|---|
| `name` | Unique among the measures of the table, and never the name of one of its columns (any case) |
| `label`, `comment`, `description` | The wording |
| `expression` | One aggregate expression over the columns of the table, in KQL. Required. Not trusted: parse it as an expression of its own before putting it into a query |
| `concept`, `conceptRef` | The concept of the value: its own, or the name of one in the catalog's concepts. At most one of the two |

## Use

```java
Schema schema = CatalogLoader.db("/my/catalog");
MeasureCatalog measures = MeasureCatalogLoader.read(in, schema); // refused if it does not fit
Measure revenue = Measures.find(measures, "orders", "revenue").orElseThrow();
```

`MeasureCheck` refuses a table the schema lacks, a measure without a name or expression, a name used
twice or equal to a column, two concepts, and a concept the schema cannot resolve. It does not parse the
expression, and it does not ask for a primary key: the identity of the rows is for whoever evaluates the
measure to ask for.

### Rewrite

```java
AggRewriter rewriter = new AggRewriter(schema, model, measures);
Rewritten r = rewriter.rewrite(
    "FIND customers c, c VIA same_customer orders o, o VIA same_order order_details od "
        + "FETCH c.country, agg(o.total_freight) freight, agg(od.units) units");
r.kql();        // plain KQL: run it with any koryki engine, on any dialect
r.columns();    // the output columns that read measures, by header:
                // {freight=OutputColumn[measures=[orders.total_freight], shown=null],
                //  per_order=OutputColumn[measures=[orders.total_freight, orders.order_count],
                //                         shown={orders.total_freight} / {orders.order_count}]}
r.violations(); // why a query was refused (then kql() is null)
r.map();        // SourceMap: carries a Range of the rewritten kql() back to the query the user wrote
```

Supported: `FIND` queries (also as `WITH` blocks, scalar sub-queries and branches of a set operation) with inner and optional (`+`) links, group keys, `agg` in `FETCH` (also inside scalar
expressions) and in `AND` conjuncts of `FILTER` (they become `HAVING`), sort and limit, and `ROLLUP` over plain columns. Everything
else is refused with a reason, never guessed at; see [REWRITE.md](docs/REWRITE.md).

A catalog can give each measure a domain of its own, as Apache Ossie's layer 3 does: `"domain": "rooted"` and, per
relation, the direction a filter travels along it (`"relations": [{"name": "fk_pet_emp", "filterDirection":
"from_to"}]`); `rewriter.rooted(Map.of("same_owner", FilterDirection.FROM_TO))` says it in code, and `shared()` is
the default. See *A domain for every measure* in [REWRITE.md](docs/REWRITE.md).

## Tests

File-based, against the fixture corpora of the repositories that own the catalogs (`measures.json`, the queries and
the goldens live there), one task each:

| Task | Corpus | Checkout |
|---|---|---|
| `./gradlew test` | `koryki-java/northwind` | `test.root` |
| `./gradlew tpcdsTest` | `koryki-java/tpcds` | `tpcds.root` |
| `./gradlew scottTest` | `koryki-java/scott`, with the cases from the Apache Ossie discussions | `scott.root` |

A checkout is given as `-D<name>` or a Gradle property of that name; without one, the sibling directory is taken.
`-Dfixtures.write=true` writes missing goldens. `./gradlew verify` runs all three and writes the record of a release,
see [VERIFICATION.md](docs/VERIFICATION.md).

## Build

```bash
./gradlew build
```

Builds against `koryki-core` from Central (or `mavenLocal`, for a core change not yet published).

## Licence

Apache License 2.0, see [LICENSE](LICENSE).
