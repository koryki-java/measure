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

import ai.koryki.catalog.schema.Concept;

/**
 * A measure of a table: an aggregate calculation that belongs to the table, such as the total
 * revenue of {@code orders}, kept under a name so that it is defined once and means the same in
 * every query.
 */
public class Measure {

    private String name;
    private String label;
    private String comment;
    private String description;

    private String expression;

    /**
     * The name of a concept in the schema's concepts: what the value of the measure is, where the
     * concept says it (type, unit, presentation). A measure has this or a {@link #concept}, or
     * neither when its type is left to be derived from the expression, but not both.
     */
    private String conceptRef;

    private Concept concept;

    /**
     * The tables whose columns the expression reads besides its own, each reached by a link to one
     * row; null or empty if it reads only its own table.
     */
    private java.util.List<MeasureJoin> joins;

    public Measure() {}

    public Measure(String name, String expression) {
        this.name = name;
        this.expression = expression;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getExpression() {
        return expression;
    }

    public void setExpression(String expression) {
        this.expression = expression;
    }

    public String getConceptRef() {
        return conceptRef;
    }

    public void setConceptRef(String conceptRef) {
        this.conceptRef = conceptRef;
    }

    public Concept getConcept() {
        return concept;
    }

    public void setConcept(Concept concept) {
        this.concept = concept;
    }

    public java.util.List<MeasureJoin> getJoins() {
        return joins;
    }

    public void setJoins(java.util.List<MeasureJoin> joins) {
        this.joins = joins;
    }
}
