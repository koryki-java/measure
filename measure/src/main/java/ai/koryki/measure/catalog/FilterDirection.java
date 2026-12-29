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

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/**
 * Which way a filter travels along a relation, for the {@link MeasureDomain#ROOTED} domain.
 * Directions are relative to the relation of the catalog: it starts at the table with the foreign
 * key (the many side) and ends at the table it references (the one side), as Apache Ossie's {@code
 * from} and {@code to}.
 */
public enum FilterDirection {
    BOTH,
    /** From the start table of the relation to its end table: from the many side to the one. */
    FROM_TO,
    /** From the end table of the relation to its start table: from the one side to the many. */
    TO_FROM,
    NONE;

    @JsonValue
    public String json() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static FilterDirection of(String text) {
        return valueOf(text.trim().toUpperCase(Locale.ROOT));
    }
}
