package com.futuremedia.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity
@Table(name = "insight_metrics")
public class InsightMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** AUDIENCE, ENGAGEMENT, PLAYS */
    @Column(nullable = false)
    private String kind;

    @Column(nullable = false)
    private String name;

    private long metricValue;

    private String color;

    private String logoUrl;

    private int sortOrder;
}
