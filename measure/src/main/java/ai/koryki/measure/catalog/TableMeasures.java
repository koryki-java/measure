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
package ai.koryki.measure.catalog;

import java.util.ArrayList;
import java.util.List;

/**
 * The measures of one table: the table's name, its own qualifier as {@code Table.qualifier} says it
 * (absent for a table with none), the measures, and whether it is a fact table. Plain data.
 */
public class TableMeasures {

    private String table;
    private List<String> qualifier;
    private Boolean fact;
    private List<Measure> measures = new ArrayList<>();

    public String getTable() {
        return table;
    }

    public void setTable(String table) {
        this.table = table;
    }

    public List<String> getQualifier() {
        return qualifier;
    }

    public void setQualifier(List<String> qualifier) {
        this.qualifier = qualifier == null ? null : new ArrayList<>(qualifier);
    }

    /**
     * Whether the table records events (sales, returns, a stock count), not things (a store, a
     * product). Null says nothing, and is false. A query that reads measures of two fact tables
     * evaluates each over its own table, see {@code AggRewriter}.
     */
    public Boolean getFact() {
        return fact;
    }

    public void setFact(Boolean fact) {
        this.fact = fact;
    }

    public List<Measure> getMeasures() {
        return measures;
    }

    public void setMeasures(List<Measure> measures) {
        this.measures = measures == null ? new ArrayList<>() : new ArrayList<>(measures);
    }
}
